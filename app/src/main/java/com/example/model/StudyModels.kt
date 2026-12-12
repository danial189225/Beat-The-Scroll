package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppTab(val route: String, val label: String) {
    HOME("home", "Home"),
    TIMER("timer", "Timer"),
    REWARDS("rewards", "Progress"),
    PLACES("places", "Places"),
    FAVOURITES("favourites", "Saved"),
}

enum class PlaceCategory(val wireValue: String, val filterLabel: String) {
    LIBRARY("library", "Libraries"),
    CENTRE("centre", "Study Centres"),
    CAFE("cafe", "Cafés");

    companion object {
        fun fromWire(raw: String?): PlaceCategory =
            entries.firstOrNull { it.wireValue == raw } ?: LIBRARY
    }
}

enum class PlacesViewState(val label: String) {
    NORMAL("Live"),
    LOADING("Loading"),
    GPS_OFF("Location Off"),
    OFFLINE("Offline"),
    EMPTY("Empty"),
}

enum class PlacesSource(val badgeLabel: String) {
    LIVE_API("Live Places API"),
    BLENDED_FALLBACK("Live + Curated Spots"),
    CACHED_FALLBACK("Curated Directory"),
    OFFLINE_CACHE("Offline Cache"),
}

data class StudyPlace(
    val id: String,
    val name: String,
    val sector: String,
    val address: String,
    val category: PlaceCategory,
    val categoryLabel: String,
    val lat: Double,
    val lng: Double,
    val defaultDistanceKm: Double,
    val rating: Double,
    val reviewCount: Int,
    val amenities: String,
    val hasWifi: Boolean = true,
    val hasPowerOutlets: Boolean = true,
    val isQuiet: Boolean = true,
    val isOpenNow: Boolean = true,
    val highlight: String,
    val openUntil: String,
    @param:DrawableRes val imageRes: Int,
    val pinTopFraction: Float,
    val pinLeftFraction: Float,
    val isFromLiveApi: Boolean = false,
)

data class ManualLocationPreset(
    val id: String,
    val label: String,
    val lat: Double,
    val lng: Double,
)

data class SuggestionMetrics(
    val score: Int,
    val reasons: List<String>,
)

data class PlaceWithScore(
    val place: StudyPlace,
    val distanceKm: Double,
    val suggestionScore: Int,
    val suggestionReasons: List<String>,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val xp: Long = 0L,
    val streakDays: Long = 0L,
    val level: Int = 1,
    val levelTitle: String = "Focus Initiate",
    val dailyGoalMins: Int = 120,
    val todayFocusMins: Int = 0,
    val challengeAccepted: Boolean = false,
    val challengeCompleted: Boolean = false,
    val badges: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val subject: String = "",
    val durationMins: Int = 25,
    val placeId: String = "",
    val placeName: String = "",
    val geofenceBonus: Boolean = false,
    val xpEarned: Int = 0,
    val status: String = "completed",
    @ServerTimestamp val completedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudySubject(
    @DocumentId val id: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FavouritePlace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val placeId: String = "",
    val placeName: String = "",
    val sector: String = "",
    val category: String = "library",
    val rating: Double = 4.5,
    val distanceKm: Double = 1.0,
    val highlight: String = "Quiet",
    @ServerTimestamp val savedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlaceReview(
    @DocumentId val id: String = "",
    val placeId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val rating: Double = 5.0,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val seededTimeLabel: String? = null,
)

data class BadgeCatalogItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val requirement: String,
)

object ValidationRules {
    val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_-]+$")
    const val MAX_DISPLAY_NAME_LEN = 80
    const val MAX_EMAIL_LEN = 120
    const val MAX_PHOTO_URL_LEN = 500
    const val MAX_SUBJECT_LEN = 60
    const val MIN_REVIEW_LEN = 10
    const val MAX_REVIEW_LEN = 500
    const val MAX_BADGES_COUNT = 10

    fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_-]"), "-").take(128)
        return cleaned.ifEmpty { "item" }
    }

    fun computeLevel(xp: Long): Pair<Int, String> {
        val level = (xp / 200L).toInt().coerceAtLeast(0) + 1
        val title = when {
            level >= 12 -> "Deep Work Master"
            level >= 9 -> "Flow Architect"
            level >= 7 -> "Focus Scholar"
            level >= 4 -> "Scroll Breaker"
            else -> "Focus Initiate"
        }
        return level to title
    }
}
