package com.example

import com.example.data.IslamabadStudyData
import com.example.model.PlaceCategory
import com.example.model.StudyPlace
import com.example.model.ValidationRules
import com.example.viewmodel.TimerUiState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class BeatTheScrollLogicTest {

    @Test
    fun newProfileStartsFromZeroWithNoPreloadedStats() {
        val profile = IslamabadStudyData.createInitialProfile(
            uid = "user_abc_123",
            displayName = "Test Student",
            email = "student@example.com",
            photoUrl = null,
        )
        assertEquals(0L, profile.xp)
        assertEquals(0L, profile.streakDays)
        assertEquals(1, profile.level)
        assertEquals("Focus Initiate", profile.levelTitle)
        assertEquals(0, profile.todayFocusMins)
        assertEquals(120, profile.dailyGoalMins)
        assertFalse(profile.challengeAccepted)
        assertFalse(profile.challengeCompleted)
        assertTrue(profile.badges.isEmpty())
        assertTrue(IslamabadStudyData.createInitialFavourites("user_abc_123").isEmpty())
    }

    @Test
    fun midnightRolloverResetsEffectiveTodayFocusMinsAndAdvancesStreakOnNextDay() {
        val dayOneMillis = 1_735_689_600_000L // 2025-01-01 00:00:00 UTC
        val sameDayLaterMillis = dayOneMillis + 3_600_000L
        val nextDayMillis = dayOneMillis + 86_400_000L
        val threeDaysLaterMillis = dayOneMillis + (3 * 86_400_000L)

        val profile = IslamabadStudyData.createInitialProfile(
            uid = "u1",
            displayName = "Student",
            email = "u1@example.com",
        ).copy(
            xp = 60L,
            streakDays = 2L,
            todayFocusMins = 45,
            updatedAt = Timestamp(Date(dayOneMillis)),
        )

        assertEquals(45, IslamabadStudyData.effectiveTodayFocusMins(profile, sameDayLaterMillis))
        assertEquals(0, IslamabadStudyData.effectiveTodayFocusMins(profile, nextDayMillis))

        val nextDayUpdate = IslamabadStudyData.computeNextDailyProgress(
            currentProfile = profile,
            sessionDurationMins = 25,
            nowMillis = nextDayMillis,
        )
        assertEquals(25, nextDayUpdate.nextTodayFocusMins)
        assertEquals(3L, nextDayUpdate.nextStreakDays)

        val missedDayUpdate = IslamabadStudyData.computeNextDailyProgress(
            currentProfile = profile,
            sessionDurationMins = 25,
            nowMillis = threeDaysLaterMillis,
        )
        assertEquals(25, missedDayUpdate.nextTodayFocusMins)
        assertEquals(1L, missedDayUpdate.nextStreakDays)
    }

    @Test
    fun haversineSortingAndSuggestionScorePrioritizeNearestOpenStudyVenue() {
        val spots = IslamabadStudyData.ISLAMABAD_STUDY_PLACES
        assertEquals(3, spots.size)

        // Coordinates right next to COMSATS Central Library (34.1986, 73.2435)
        val userLat = 34.1980
        val userLng = 73.2430
        val sorted = spots.sortedBy { IslamabadStudyData.haversineKm(userLat, userLng, it.lat, it.lng) }
        assertEquals("comsats-abbottabad-library", sorted.first().id)
        assertTrue(IslamabadStudyData.haversineKm(userLat, userLng, sorted.first().lat, sorted.first().lng) < 0.2)

        val topMetrics = IslamabadStudyData.computeSuggestionScore(sorted.first(), 0.08)
        val unratedSpot = StudyPlace(
            id = "osm_node_999",
            name = "Campus Reading Room",
            sector = "Campus",
            address = "University Road",
            category = PlaceCategory.LIBRARY,
            categoryLabel = "Library",
            lat = 34.1985,
            lng = 73.2435,
            defaultDistanceKm = 0.1,
            rating = 0.0,
            reviewCount = 0,
            amenities = "Wi-Fi · Outlets · Quiet",
            hasWifi = true,
            hasPowerOutlets = true,
            isQuiet = true,
            isOpenNow = true,
            highlight = "Quiet",
            openUntil = "Open Now",
            imageRes = 0,
            pinTopFraction = 0.5f,
            pinLeftFraction = 0.5f,
            isFromLiveApi = true,
        )
        val unratedMetrics = IslamabadStudyData.computeSuggestionScore(unratedSpot, 0.1)
        assertTrue(topMetrics.score in 80..100)
        assertTrue(unratedMetrics.score >= 85)
    }

    @Test
    fun badgesUnlockFromRealCompletedSessionsOnly() {
        val unlocked = IslamabadStudyData.evaluateUnlockedBadges(
            existingBadges = emptyList(),
            completedSessionsCount = 1,
            latestDurationMins = 45,
            streakDays = 7L,
            todayFocusMins = 120,
            dailyGoalMins = 120,
            geofenceBonus = true,
        )
        assertTrue(unlocked.containsAll(listOf("first-session", "deep-worker", "scroll-beater", "goal-crusher", "spot-explorer")))
    }

    @Test
    fun validationRulesAndFocusLockStateBehaveDeterministically() {
        assertEquals("osm_node_123-abc", ValidationRules.sanitizeId("osm_node_123/abc"))
        assertEquals(1 to "Focus Initiate", ValidationRules.computeLevel(0L))
        assertEquals(4 to "Scroll Breaker", ValidationRules.computeLevel(600L))

        val idleState = TimerUiState(hasStarted = false)
        assertFalse(idleState.isFocusLockActive)
        val lockedState = TimerUiState(hasStarted = true, isRunning = true)
        assertTrue(lockedState.isFocusLockActive)
    }

    @Test
    fun buildConfigContainsNonEmptyPlacesEndpointsAndNoHardcodedGoogleKey() {
        assertTrue(BuildConfig.PLACES_API_PRIMARY_URL.startsWith("https://"))
        assertTrue(BuildConfig.PLACES_API_FALLBACK_URL.startsWith("https://"))
        assertFalse(BuildConfig.PLACES_API_KEY.startsWith("AIza"))
    }
}
