package com.example.data

import android.util.Log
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
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

data class PlacesFetchResult(
    val places: List<StudyPlace>,
    val source: PlacesSource,
    val noticeMessage: String? = null,
)

/**
 * Queries OpenStreetMap Overpass Places API around the user's coordinates for
 * libraries, study centres / co-working / campus halls, and study cafés.
 * Automatically blends or falls back to cached Islamabad study spots on error,
 * rate-limit, offline state, or sparse local coverage.
 */
class PlacesApiService {

    suspend fun fetchNearbyStudyPlaces(
        lat: Double,
        lng: Double,
        category: PlaceCategory? = null,
        radiusMeters: Int = 5000,
    ): PlacesFetchResult = withContext(Dispatchers.IO) {
        val fallbackSpots = IslamabadStudyData.ISLAMABAD_STUDY_PLACES
        val query = buildOverpassQuery(lat, lng, category, radiusMeters)

        var lastError: Exception? = null
        for (endpoint in OVERPASS_ENDPOINTS) {
            try {
                val rawResponse = postOverpassQuery(endpoint, query)
                val trimmed = rawResponse.trimStart()
                if (!trimmed.startsWith("{")) {
                    Log.w(TAG, "Places API returned non-JSON response from $endpoint; falling back cleanly.")
                    lastError = IllegalStateException("non_json_response")
                    continue
                }
                val parsed = parseOverpassResponse(trimmed, lat, lng)
                if (parsed.isNotEmpty()) {
                    val blended = mergePlaces(livePlaces = parsed, fallbackPlaces = fallbackSpots)
                    return@withContext if (parsed.size >= 4) {
                        PlacesFetchResult(
                            places = blended,
                            source = PlacesSource.LIVE_API,
                            noticeMessage = "Live Places API · Found ${parsed.size} nearby study venues",
                        )
                    } else {
                        PlacesFetchResult(
                            places = blended,
                            source = PlacesSource.BLENDED_FALLBACK,
                            noticeMessage = "Showing curated nearby spots + ${parsed.size} live venues",
                        )
                    }
                } else {
                    return@withContext PlacesFetchResult(
                        places = fallbackSpots,
                        source = PlacesSource.CACHED_FALLBACK,
                        noticeMessage = "Showing curated nearby spots",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Places API request failed on $endpoint: ${e.message}")
                lastError = e
            }
        }

        if (lastError != null) {
            Log.i(TAG, "Using curated fallback study spots (${lastError.javaClass.simpleName})")
        }
        PlacesFetchResult(
            places = fallbackSpots,
            source = PlacesSource.CACHED_FALLBACK,
            noticeMessage = "Showing curated nearby spots",
        )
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
                throw IllegalStateException("rate limit reached")
            }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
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

            // Deterministic baseline rating when OSM lacks user ratings
            val hashOffset = (abs(osmId % 6).toDouble()) * 0.1
            val rating = (4.2 + hashOffset).coerceIn(4.0, 4.9)
            val reviewCount = 18 + abs((osmId % 45).toInt())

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

    companion object {
        private const val TAG = "PlacesApiService"
        private const val CONNECT_TIMEOUT_MS = 6500
        private const val READ_TIMEOUT_MS = 8500
        private val OVERPASS_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
        )
    }
}
