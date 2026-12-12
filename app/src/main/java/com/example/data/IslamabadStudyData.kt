package com.example.data

import com.example.R
import com.example.model.BadgeCatalogItem
import com.example.model.FavouritePlace
import com.example.model.ManualLocationPreset
import com.example.model.PlaceCategory
import com.example.model.PlaceReview
import com.example.model.StudyPlace
import com.example.model.SuggestionMetrics
import com.example.model.UserProfile
import com.example.model.ValidationRules
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object IslamabadStudyData {
    // Default user reference coordinates in central Abbottabad
    const val DEFAULT_ISB_LAT = 34.1700
    const val DEFAULT_ISB_LNG = 73.2400

    val MANUAL_LOCATION_PRESETS = listOf(
        ManualLocationPreset("comsats_atd", "COMSATS Abbottabad Campus", 34.1986, 73.2435),
        ManualLocationPreset("nawan_shehr", "Nawan Shehr, Abbottabad", 34.1654, 73.2660),
        ManualLocationPreset("atd_gpo", "Mall Road / Cantonment, Abbottabad", 34.1489, 73.2145),
        ManualLocationPreset("isb_h12", "Islamabad · Sector H-12 / F-6", 33.6462, 72.9998),
    )

    val PRESET_MINUTES = listOf(25, 45, 60)
    val GOAL_PRESET_MINUTES = listOf(60, 90, 120, 180, 240)

    val BADGE_CATALOG = listOf(
        BadgeCatalogItem(
            id = "first-session",
            title = "First Session",
            subtitle = "Block #1",
            requirement = "Complete 1 verified focus session",
        ),
        BadgeCatalogItem(
            id = "deep-worker",
            title = "Deep Worker",
            subtitle = "45m+ Lock",
            requirement = "Complete a 45m+ focus block",
        ),
        BadgeCatalogItem(
            id = "scroll-beater",
            title = "Scroll Beater",
            subtitle = "Streak",
            requirement = "Maintain a 7+ day focus streak",
        ),
        BadgeCatalogItem(
            id = "goal-crusher",
            title = "Goal Crusher",
            subtitle = "100% Daily",
            requirement = "Hit 100% of your daily study goal",
        ),
        BadgeCatalogItem(
            id = "spot-explorer",
            title = "Spot Explorer",
            subtitle = "Geofence XP",
            requirement = "Finish a session at a tagged study spot",
        ),
    )

    fun evaluateUnlockedBadges(
        existingBadges: List<String>,
        completedSessionsCount: Int,
        latestDurationMins: Int,
        streakDays: Long,
        todayFocusMins: Int,
        dailyGoalMins: Int,
        geofenceBonus: Boolean,
    ): List<String> {
        val unlocked = LinkedHashSet(existingBadges)
        if (completedSessionsCount >= 1) unlocked += "first-session"
        if (latestDurationMins >= 45 || completedSessionsCount >= 3) unlocked += "deep-worker"
        if (streakDays >= 7L) unlocked += "scroll-beater"
        if (todayFocusMins >= dailyGoalMins) unlocked += "goal-crusher"
        if (geofenceBonus) unlocked += "spot-explorer"
        return unlocked.take(ValidationRules.MAX_BADGES_COUNT)
    }

    val ISLAMABAD_STUDY_PLACES = listOf(
        StudyPlace(
            id = "cactus-coffee-abbottabad",
            name = "Cactus Coffee Abbottabad",
            sector = "Nawan Shehr",
            address = "Nawan Shehr, Murree Road, Abbottabad",
            category = PlaceCategory.CAFE,
            categoryLabel = "Café",
            lat = 34.1654,
            lng = 73.2660,
            defaultDistanceKm = 2.4,
            rating = 4.7,
            reviewCount = 86,
            amenities = "Wi-Fi · Power Outlets · Cozy Quiet Seating",
            hasWifi = true,
            hasPowerOutlets = true,
            isQuiet = true,
            isOpenNow = true,
            highlight = "Cozy Quiet Seating",
            openUntil = "Open Now",
            imageRes = R.drawable.place_cactus_coffee,
            pinTopFraction = 0.56f,
            pinLeftFraction = 0.76f,
        ),
        StudyPlace(
            id = "jalal-baba-auditorium",
            name = "Jalal Baba Auditorium & Study Hall",
            sector = "Mall Road / Cantonment",
            address = "Mall Road / Cantonment Area, Abbottabad",
            category = PlaceCategory.CENTRE,
            categoryLabel = "Study Centre",
            lat = 34.1489,
            lng = 73.2145,
            defaultDistanceKm = 3.3,
            rating = 4.6,
            reviewCount = 74,
            amenities = "Quiet Reading Zone · Spacious Seating · Power Outlets",
            hasWifi = false,
            hasPowerOutlets = true,
            isQuiet = true,
            isOpenNow = true,
            highlight = "Quiet Reading Zone",
            openUntil = "Open Today",
            imageRes = R.drawable.place_jalal_baba,
            pinTopFraction = 0.74f,
            pinLeftFraction = 0.24f,
        ),
        StudyPlace(
            id = "comsats-abbottabad-library",
            name = "COMSATS Central Library",
            sector = "University Road, Tobe Camp",
            address = "COMSATS University Abbottabad Campus, University Road, Tobe Camp, Abbottabad",
            category = PlaceCategory.LIBRARY,
            categoryLabel = "Library",
            lat = 34.1986,
            lng = 73.2435,
            defaultDistanceKm = 3.2,
            rating = 4.9,
            reviewCount = 142,
            amenities = "Fast Wi-Fi · Silent Study Zone · Power Outlets",
            hasWifi = true,
            hasPowerOutlets = true,
            isQuiet = true,
            isOpenNow = true,
            highlight = "Silent Study Zone",
            openUntil = "Open Now",
            imageRes = R.drawable.place_comsats_library,
            pinTopFraction = 0.22f,
            pinLeftFraction = 0.50f,
        ),
    )

    val DEFAULT_REVIEWS_BY_PLACE: Map<String, List<PlaceReview>> = emptyMap()

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return ((r * c * 100.0).roundToInt() / 100.0)
    }

    /**
     * Computes a 0-100 smart Suggestion Score weighing proximity (40 pts),
     * rating quality (25 pts), open status (15 pts), and study amenities (20 pts).
     */
    fun computeSuggestionScore(place: StudyPlace, distanceKm: Double): SuggestionMetrics {
        val proximityPts = 40.0 * exp(-distanceKm.coerceAtLeast(0.0) / 4.5)
        val ratingPts = if (place.rating > 0.0) {
            (place.rating.coerceIn(0.0, 5.0) / 5.0) * 25.0
        } else {
            18.0
        }
        val openPts = if (place.isOpenNow) 15.0 else 0.0
        val amenityPts = (if (place.hasWifi) 7.0 else 0.0) +
            (if (place.hasPowerOutlets) 7.0 else 0.0) +
            (if (place.isQuiet) 6.0 else 0.0)

        val total = (proximityPts + ratingPts + openPts + amenityPts).roundToInt().coerceIn(0, 100)

        val reasons = buildList {
            if (distanceKm <= 1.5) {
                add(String.format(Locale.US, "Close by (%.1f km)", distanceKm))
            } else {
                add(String.format(Locale.US, "%.1f km away", distanceKm))
            }
            if (place.isOpenNow) add("Open now")
            if (place.isQuiet && place.hasWifi && place.hasPowerOutlets) {
                add("Quiet · Wi-Fi · Outlets")
            } else {
                if (place.hasWifi) add("Wi-Fi")
                if (place.hasPowerOutlets) add("Outlets")
                if (place.isQuiet) add("Quiet zone")
            }
            if (place.rating >= 4.7) {
                add(String.format(Locale.US, "%.1f★ rated", place.rating))
            }
        }
        return SuggestionMetrics(score = total, reasons = reasons)
    }

    fun resolvePlaceForFavourite(fav: FavouritePlace, knownPlaces: List<StudyPlace>): StudyPlace {
        knownPlaces.find { it.id == fav.placeId }?.let { return it }
        val category = PlaceCategory.fromWire(fav.category)
        return StudyPlace(
            id = fav.placeId,
            name = fav.placeName,
            sector = fav.sector,
            address = fav.sector,
            category = category,
            categoryLabel = when (category) {
                PlaceCategory.LIBRARY -> "Library"
                PlaceCategory.CENTRE -> "Study Centre"
                PlaceCategory.CAFE -> "Café"
            },
            lat = DEFAULT_ISB_LAT,
            lng = DEFAULT_ISB_LNG,
            defaultDistanceKm = fav.distanceKm,
            rating = fav.rating,
            reviewCount = 0,
            amenities = "Power Outlets · ${fav.highlight}",
            hasWifi = category != PlaceCategory.CENTRE,
            hasPowerOutlets = true,
            isQuiet = true,
            isOpenNow = true,
            highlight = fav.highlight,
            openUntil = "Open Now",
            imageRes = when (category) {
                PlaceCategory.CAFE -> R.drawable.place_cactus_coffee
                PlaceCategory.CENTRE -> R.drawable.place_jalal_baba
                PlaceCategory.LIBRARY -> R.drawable.place_comsats_library
            },
            pinTopFraction = 0.5f,
            pinLeftFraction = 0.5f,
        )
    }

    data class DailyProgressUpdate(
        val nextTodayFocusMins: Int,
        val nextStreakDays: Long,
    )

    fun computeNextDailyProgress(
        currentProfile: UserProfile,
        sessionDurationMins: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): DailyProgressUpdate {
        val safeDuration = sessionDurationMins.coerceIn(1, 180)
        val lastUpdated = currentProfile.updatedAt?.toDate()
        val dayDiff = if (lastUpdated != null) {
            calendarDayDiff(lastUpdated, Date(nowMillis))
        } else {
            0L
        }

        val baseTodayMins = if (dayDiff == 0L) currentProfile.todayFocusMins.coerceAtLeast(0) else 0
        val nextTodayMins = (baseTodayMins + safeDuration).coerceIn(0, 1440)
        val nextStreakDays = when {
            currentProfile.streakDays <= 0L -> 1L
            dayDiff == 0L -> currentProfile.streakDays.coerceAtLeast(1L)
            dayDiff == 1L -> (currentProfile.streakDays + 1L).coerceAtMost(10_000L)
            else -> 1L
        }
        return DailyProgressUpdate(
            nextTodayFocusMins = nextTodayMins,
            nextStreakDays = nextStreakDays,
        )
    }

    fun effectiveTodayFocusMins(
        profile: UserProfile,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        val lastUpdated = profile.updatedAt?.toDate() ?: return profile.todayFocusMins.coerceAtLeast(0)
        val dayDiff = calendarDayDiff(lastUpdated, Date(nowMillis))
        return if (dayDiff == 0L) profile.todayFocusMins.coerceAtLeast(0) else 0
    }

    private fun calendarDayDiff(fromDate: Date, toDate: Date): Long {
        val startCal = Calendar.getInstance().apply {
            time = fromDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            time = toDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMs = endCal.timeInMillis - startCal.timeInMillis
        if (diffMs <= 0L) return 0L
        return (diffMs + 43_200_000L) / 86_400_000L
    }

    fun createInitialProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String? = null,
    ): UserProfile {
        val safeName = displayName.trim().ifEmpty { "Student" }.take(ValidationRules.MAX_DISPLAY_NAME_LEN)
        val safeEmail = email.trim().ifEmpty { "student@beatthescroll.app" }.take(ValidationRules.MAX_EMAIL_LEN)
        val safePhoto = photoUrl?.trim()?.take(ValidationRules.MAX_PHOTO_URL_LEN)?.takeIf { it.isNotEmpty() }
        val (initialLevel, initialTitle) = ValidationRules.computeLevel(0L)
        return UserProfile(
            uid = ValidationRules.sanitizeId(uid),
            displayName = safeName,
            email = safeEmail,
            photoUrl = safePhoto,
            xp = 0L,
            streakDays = 0L,
            level = initialLevel,
            levelTitle = initialTitle,
            dailyGoalMins = 120,
            todayFocusMins = 0,
            challengeAccepted = false,
            challengeCompleted = false,
            badges = emptyList(),
        )
    }

    @Suppress("UNUSED_PARAMETER")
    fun createInitialFavourites(userId: String): List<FavouritePlace> = emptyList()
}
