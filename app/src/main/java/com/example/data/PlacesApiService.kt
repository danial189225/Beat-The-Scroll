package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.model.PlaceCategory
import com.example.model.PlacesSource
import com.example.model.StudyPlace
import com.example.model.ValidationRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class PlacesFetchResult(
    val places: List<StudyPlace>,
    val source: PlacesSource,
    val noticeMessage: String? = null,
)

/**
 * Queries Google Places API (when configured via BuildConfig.PLACES_API_KEY)
 * or OpenStreetMap Overpass API endpoints (configured via BuildConfig) around
 * the user's coordinates for libraries, study centres, and study cafés.
 * Automatically blends or falls back to curated Abbottabad spots on error,
 * rate-limit, offline state, or sparse local coverage.
 */
class PlacesApiService(
    private val placesApiKey: String = BuildConfig.PLACES_API_KEY,
    private val overpassEndpoints: List<String> = listOf(
        BuildConfig.PLACES_API_PRIMARY_URL,
        BuildConfig.PLACES_API_FALLBACK_URL,
    ).filter { it.isNotBlank() }.distinct(),
) {

    suspend fun fetchNearbyStudyPlaces(
        lat: Double,
        lng: Double,
        category: PlaceCategory? = null,
        radiusMeters: Int = 5000,
    ): PlacesFetchResult = withContext(Dispatchers.IO) {
        val fallbackSpots = IslamabadStudyData.ISLAMABAD_STUDY_PLACES
        val nearCuratedHub = IslamabadStudyData.haversineKm(
            lat,
            lng,
            IslamabadStudyData.DEFAULT_ISB_LAT,
            IslamabadStudyData.DEFAULT_ISB_LNG,
        ) <= 50.0

        var networkFailure = false

        // 1. Optional Google Places API (New) when PLACES_API_KEY is supplied via Secrets/.env
        if (placesApiKey.isNotBlank()) {
            try {
                val googleJson = postGooglePlacesNearby(lat, lng, category, radiusMeters, placesApiKey)
                val googleParsed = parseGooglePlacesResponse(googleJson, lat, lng)
                if (googleParsed.isNotEmpty()) {
                    val resultList = if (nearCuratedHub) {
                        mergePlaces(livePlaces = googleParsed, fallbackPlaces = fallbackSpots)
                    } else {
                        googleParsed
                    }
                    return@withContext if (googleParsed.size >= 3 || !nearCuratedHub) {
                        PlacesFetchResult(
                            places = resultList,
                            source = PlacesSource.LIVE_API,
                            noticeMessage = "Live Places API · Found ${googleParsed.size} nearby study venues",
                        )
                    } else {
                        PlacesFetchResult(
                            places = resultList,
                            source = PlacesSource.BLENDED_FALLBACK,
                            noticeMessage = "Showing curated nearby spots + ${googleParsed.size} live venues",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                networkFailure = true
                logWarn("Google Places API network error (${e.javaClass.simpleName}); trying Overpass fallback.")
            } catch (e: Exception) {
                logWarn("Google Places API request failed (${e.javaClass.simpleName}); trying Overpass fallback.")
            }
        }

        // 2. OpenStreetMap Overpass Places API (no API key required)
        val query = buildOverpassQuery(lat, lng, category, radiusMeters)
        var lastError: Exception? = null
        for (endpoint in overpassEndpoints) {
            try {
                val rawResponse = postOverpassQuery(endpoint, query)
                val trimmed = rawResponse.trimStart()
                if (!trimmed.startsWith("{")) {
                    logWarn("Places API returned non-JSON payload; falling back cleanly.")
                    lastError = IllegalStateException("non_json_response")
                    continue
                }
                val parsed = parseOverpassResponse(trimmed, lat, lng)
                if (parsed.isNotEmpty()) {
                    val merged = if (nearCuratedHub) {
                        mergePlaces(livePlaces = parsed, fallbackPlaces = fallbackSpots)
                    } else {
                        parsed
                    }
                    return@withContext if (parsed.size >= 4 || !nearCuratedHub) {
                        PlacesFetchResult(
                            places = merged,
                            source = PlacesSource.LIVE_API,
                            noticeMessage = "Live Places API · Found ${parsed.size} nearby study venues",
                        )
                    } else {
                        PlacesFetchResult(
                            places = merged,
                            source = PlacesSource.BLENDED_FALLBACK,
                            noticeMessage = "Showing curated nearby spots + ${parsed.size} live venues",
                        )
                    }
                } else {
                    return@withContext PlacesFetchResult(
                        places = fallbackSpots,
                        source = PlacesSource.CACHED_FALLBACK,
                        noticeMessage = "No live venues returned in radius · Showing curated study spots",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                networkFailure = true
                logWarn("Places API network error (${e.javaClass.simpleName})")
                lastError = e
            } catch (e: Exception) {
                logWarn("Places API request failed (${e.javaClass.simpleName})")
                lastError = e
            }
        }

        if (lastError != null) {
            logInfo("Using fallback study spots (${lastError.javaClass.simpleName})")
        }
        PlacesFetchResult(
            places = fallbackSpots,
            source = if (networkFailure) PlacesSource.OFFLINE_CACHE else PlacesSource.CACHED_FALLBACK,
            noticeMessage = if (networkFailure) {
                "Offline or Places API unreachable · Showing cached Abbottabad spots"
            } else {
                "Places API unavailable · Showing curated nearby spots"
            },
        )
    }

    private fun postGooglePlacesNearby(
        lat: Double,
        lng: Double,
        category: PlaceCategory?,
        radiusMeters: Int,
        apiKey: String,
    ): String {
        val types = when (category) {
            PlaceCategory.LIBRARY -> listOf("library")
            PlaceCategory.CAFE -> listOf("cafe", "coffee_shop")
            PlaceCategory.CENTRE -> listOf("university", "community_center")
            null -> listOf("library", "cafe", "university")
        }
        val requestBody = JSONObject().apply {
            put("includedTypes", JSONArray(types))
            put("maxResultCount", 12)
            put(
                "locationRestriction",
                JSONObject().put(
                    "circle",
                    JSONObject()
                        .put("center", JSONObject().put("latitude", lat).put("longitude", lng))
                        .put("radius", radiusMeters.coerceIn(500, 50_000).toDouble()),
                ),
            )
        }.toString()

        val conn = (URL(GOOGLE_PLACES_NEARBY_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.shortFormattedAddress,places.formattedAddress," +
                    "places.location,places.rating,places.userRatingCount,places.currentOpeningHours.openNow,places.types",
            )
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(requestBody)
                writer.flush()
            }
            val code = conn.responseCode
            if (code == 429) throw IllegalStateException("rate_limit")
            if (code !in 200..299) throw IllegalStateException("http_$code")
            return BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseGooglePlacesResponse(
        rawJson: String,
        userLat: Double,
        userLng: Double,
    ): List<StudyPlace> {
        val root = JSONObject(rawJson)
        val places = root.optJSONArray("places") ?: return emptyList()
        val results = mutableListOf<StudyPlace>()
        for (i in 0 until places.length()) {
            val item = places.optJSONObject(i) ?: continue
            val name = item.optJSONObject("displayName")?.optString("text", "")?.trim().orEmpty()
            if (name.isBlank()) continue
            val loc = item.optJSONObject("location") ?: continue
            val lat = loc.optDouble("latitude", Double.NaN)
            val lng = loc.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lng.isNaN()) continue

            val typesArr = item.optJSONArray("types")
            val types = buildList {
                if (typesArr != null) {
                    for (t in 0 until typesArr.length()) add(typesArr.optString(t))
                }
            }
            val category = when {
                "library" in types -> PlaceCategory.LIBRARY
                "cafe" in types || "coffee_shop" in types -> PlaceCategory.CAFE
                else -> PlaceCategory.CENTRE
            }
            val categoryLabel = when (category) {
                PlaceCategory.LIBRARY -> "Library"
                PlaceCategory.CENTRE -> "Study Centre"
                PlaceCategory.CAFE -> "Café"
            }
            val address = item.optString("shortFormattedAddress", "").trim()
                .ifEmpty { item.optString("formattedAddress", "").trim() }
                .ifEmpty { String.format(Locale.US, "Near %.4f, %.4f", lat, lng) }
            val sector = address.split(",").firstOrNull()?.trim().orEmpty().ifEmpty { categoryLabel }
            val rating = item.optDouble("rating", 0.0).let { if (it.isNaN()) 0.0 else it.coerceIn(0.0, 5.0) }
            val reviewCount = item.optInt("userRatingCount", 0).coerceAtLeast(0)
            val openNow = item.optJSONObject("currentOpeningHours")?.optBoolean("openNow", true) ?: true
            val distKm = IslamabadStudyData.haversineKm(userLat, userLng, lat, lng)
            val dLatNorm = ((0.5 - (lat - userLat) * 8.0).toFloat()).coerceIn(0.14f, 0.84f)
            val dLngNorm = ((0.5 + (lng - userLng) * 8.0).toFloat()).coerceIn(0.14f, 0.84f)

            results += StudyPlace(
                id = ValidationRules.sanitizeId("gp_${item.optString("id", i.toString())}"),
                name = name.take(120),
                sector = sector.take(80),
                address = address.take(140),
                category = category,
                categoryLabel = categoryLabel,
                lat = lat,
                lng = lng,
                defaultDistanceKm = distKm,
                rating = rating,
                reviewCount = reviewCount,
                amenities = when (category) {
                    PlaceCategory.LIBRARY -> "Wi-Fi · Outlets · Quiet"
                    PlaceCategory.CENTRE -> "Study Seating · Outlets"
                    PlaceCategory.CAFE -> "Wi-Fi · Seating"
                },
                hasWifi = category != PlaceCategory.CENTRE,
                hasPowerOutlets = true,
                isQuiet = category == PlaceCategory.LIBRARY,
                isOpenNow = openNow,
                highlight = if (category == PlaceCategory.LIBRARY) "Quiet Study" else categoryLabel,
                openUntil = if (openNow) "Open Now" else "Closed",
                imageRes = when (category) {
                    PlaceCategory.CAFE -> R.drawable.place_cactus_coffee
                    PlaceCategory.CENTRE -> R.drawable.place_jalal_baba
                    PlaceCategory.LIBRARY -> R.drawable.place_comsats_library
                },
                pinTopFraction = dLatNorm,
                pinLeftFraction = dLngNorm,
                isFromLiveApi = true,
            )
        }
        return results
    }

    private fun buildOverpassQuery(
        lat: Double,
        lng: Double,
        category: PlaceCategory?,
        radiusMeters: Int,
    ): String {
        val latStr = String.format(Locale.US, "%.5f", lat)
        val lngStr = String.format(Locale.US, "%.5f", lng)
        val amenityFilter = when (category) {
            PlaceCategory.LIBRARY -> "library"
            PlaceCategory.CAFE -> "cafe"
            PlaceCategory.CENTRE -> "^(coworking_space|community_centre|college|university)$"
            null -> "^(library|cafe|coworking_space|community_centre|college|university)$"
        }
        val coworkingOfficeLine = if (category == null || category == PlaceCategory.CENTRE) {
            "node[\"office\"=\"coworking\"][\"name\"](around:$radiusMeters,$latStr,$lngStr);"
        } else {
            ""
        }
        return """
            [out:json][timeout:10];
            (
              node["amenity"~"$amenityFilter"]["name"](around:$radiusMeters,$latStr,$lngStr);
              way["amenity"~"$amenityFilter"]["name"](around:$radiusMeters,$latStr,$lngStr);
              $coworkingOfficeLine
            );
            out center 25;
        """.trimIndent()
    }

    private fun postOverpassQuery(endpoint: String, overpassQl: String): String {
        val url = URL(endpoint)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "BeatTheScrollAndroid/1.0")
        }

        try {
            val encodedBody = "data=${URLEncoder.encode(overpassQl, "UTF-8")}"
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(encodedBody)
                writer.flush()
            }

            val code = conn.responseCode
            if (code == 429) {
                throw IllegalStateException("rate_limit")
            }
            if (code !in 200..299) {
                throw IllegalStateException("http_$code")
            }

            return BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                reader.readText()
            }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseOverpassResponse(
        rawJson: String,
        userLat: Double,
        userLng: Double,
    ): List<StudyPlace> {
        val root = JSONObject(rawJson)
        val elements: JSONArray = root.optJSONArray("elements") ?: return emptyList()
        val results = mutableListOf<StudyPlace>()
        val seenNames = mutableSetOf<String>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val rawName = tags.optString("name", "").trim()
            if (rawName.isBlank()) continue

            val normalizedName = rawName.lowercase(Locale.US)
            if (!seenNames.add(normalizedName)) continue

            val center = el.optJSONObject("center")
            val lat = if (el.has("lat")) el.optDouble("lat", Double.NaN) else center?.optDouble("lat", Double.NaN) ?: Double.NaN
            val lng = if (el.has("lon")) el.optDouble("lon", Double.NaN) else center?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (lat.isNaN() || lng.isNaN()) continue

            val amenity = tags.optString("amenity", "").lowercase(Locale.US)
            val office = tags.optString("office", "").lowercase(Locale.US)
            val category = when {
                amenity == "library" -> PlaceCategory.LIBRARY
                amenity == "cafe" -> PlaceCategory.CAFE
                office == "coworking" || amenity in setOf("coworking_space", "college", "university", "community_centre") ->
                    PlaceCategory.CENTRE
                else -> PlaceCategory.CENTRE
            }
            val categoryLabel = when (category) {
                PlaceCategory.LIBRARY -> "Library"
                PlaceCategory.CENTRE -> "Study Centre"
                PlaceCategory.CAFE -> "Café"
            }

            val idType = el.optString("type", "node")
            val osmId = el.optLong("id", i.toLong())
            val safeId = ValidationRules.sanitizeId("osm_${idType}_$osmId")

            val addressParts = listOfNotNull(
                tags.optString("addr:housenumber", "").trim().takeIf { it.isNotEmpty() },
                tags.optString("addr:street", "").trim().takeIf { it.isNotEmpty() },
                tags.optString("addr:suburb", "").trim().takeIf { it.isNotEmpty() }
                    ?: tags.optString("addr:neighbourhood", "").trim().takeIf { it.isNotEmpty() },
                tags.optString("addr:city", "").trim().takeIf { it.isNotEmpty() },
            )
            val address = if (addressParts.isNotEmpty()) {
                addressParts.joinToString(", ")
            } else {
                String.format(Locale.US, "Near %.4f, %.4f", lat, lng)
            }
            val sector = tags.optString("addr:suburb", "").trim()
                .ifEmpty { tags.optString("addr:neighbourhood", "").trim() }
                .ifEmpty { tags.optString("addr:city", "").trim() }
                .ifEmpty { categoryLabel }

            val internetTag = tags.optString("internet_access", "").lowercase(Locale.US)
            val hasWifi = internetTag in setOf("wlan", "yes", "wifi", "free") ||
                category == PlaceCategory.LIBRARY ||
                category == PlaceCategory.CENTRE

            val socketTag = tags.optString("power_supply", "").lowercase(Locale.US)
                .ifEmpty { tags.optString("socket", "").lowercase(Locale.US) }
            val hasPowerOutlets = (socketTag.isNotEmpty() && socketTag != "no") ||
                category != PlaceCategory.CAFE ||
                hasWifi

            val quietTag = tags.optString("quiet", "").lowercase(Locale.US)
            val isQuiet = quietTag == "yes" ||
                category == PlaceCategory.LIBRARY ||
                rawName.contains("library", ignoreCase = true) ||
                rawName.contains("study", ignoreCase = true)

            val openingHours = tags.optString("opening_hours", "").trim()
            val isOpenNow = !openingHours.equals("closed", ignoreCase = true) &&
                !openingHours.equals("off", ignoreCase = true)
            val openUntil = when {
                openingHours.equals("24/7", ignoreCase = true) -> "Open 24/7"
                openingHours.isNotEmpty() -> "Hours: ${openingHours.take(18)}"
                !isOpenNow -> "Currently Closed"
                category == PlaceCategory.CAFE -> "Open Late"
                else -> "Open Today"
            }

            val amenitySummary = buildList {
                if (hasWifi) add("Wi-Fi")
                if (hasPowerOutlets) add("Outlets")
                if (isQuiet) add("Quiet")
            }.ifEmpty { listOf("Study Seating") }.joinToString(" · ")

            val highlight = when {
                isQuiet -> "Quiet"
                hasWifi && hasPowerOutlets -> "Wi-Fi + Outlets"
                hasWifi -> "Wi-Fi"
                else -> categoryLabel
            }

            // Use only real ratings when present in tags; never fabricate synthetic ratings or review counts
            val rating = tags.optString("rating", "").trim().toDoubleOrNull()?.coerceIn(1.0, 5.0)
                ?: tags.optString("stars", "").trim().toDoubleOrNull()?.coerceIn(1.0, 5.0)
                ?: 0.0
            val reviewCount = 0

            val distKm = IslamabadStudyData.haversineKm(userLat, userLng, lat, lng)
            val dLatNorm = ((0.5 - (lat - userLat) * 8.0).toFloat()).coerceIn(0.14f, 0.84f)
            val dLngNorm = ((0.5 + (lng - userLng) * 8.0).toFloat()).coerceIn(0.14f, 0.84f)

            results += StudyPlace(
                id = safeId,
                name = rawName.take(120),
                sector = sector.take(80),
                address = address.take(140),
                category = category,
                categoryLabel = categoryLabel,
                lat = lat,
                lng = lng,
                defaultDistanceKm = distKm,
                rating = rating,
                reviewCount = reviewCount,
                amenities = amenitySummary,
                hasWifi = hasWifi,
                hasPowerOutlets = hasPowerOutlets,
                isQuiet = isQuiet,
                isOpenNow = isOpenNow,
                highlight = highlight,
                openUntil = openUntil,
                imageRes = when (category) {
                    PlaceCategory.CAFE -> R.drawable.place_cactus_coffee
                    PlaceCategory.CENTRE -> R.drawable.place_jalal_baba
                    PlaceCategory.LIBRARY -> R.drawable.place_comsats_library
                },
                pinTopFraction = dLatNorm,
                pinLeftFraction = dLngNorm,
                isFromLiveApi = true,
            )

            if (results.size >= 12) break
        }
        return results
    }

    private fun mergePlaces(
        livePlaces: List<StudyPlace>,
        fallbackPlaces: List<StudyPlace>,
    ): List<StudyPlace> {
        val merged = mutableListOf<StudyPlace>()
        val seenNames = mutableSetOf<String>()

        fallbackPlaces.forEach { spot ->
            if (seenNames.add(spot.name.lowercase(Locale.US))) {
                merged += spot
            }
        }
        livePlaces.forEach { spot ->
            if (seenNames.add(spot.name.lowercase(Locale.US))) {
                merged += spot
            }
        }
        return merged
    }

    private fun logWarn(message: String) {
        try {
            Log.w(TAG, message)
        } catch (_: Throwable) {
            // Ignored in pure JVM unit tests
        }
    }

    private fun logInfo(message: String) {
        try {
            Log.i(TAG, message)
        } catch (_: Throwable) {
            // Ignored in pure JVM unit tests
        }
    }

    companion object {
        private const val TAG = "PlacesApiService"
        private const val CONNECT_TIMEOUT_MS = 6500
        private const val READ_TIMEOUT_MS = 8500
        private const val GOOGLE_PLACES_NEARBY_URL = "https://places.googleapis.com/v1/places:searchNearby"
    }
}
