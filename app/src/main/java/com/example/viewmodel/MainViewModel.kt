package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BeatTheScrollRepository
import com.example.data.IslamabadStudyData
import com.example.data.PlacesApiService
import com.example.model.AppTab
import com.example.model.FavouritePlace
import com.example.model.FocusSession
import com.example.model.PlaceCategory
import com.example.model.PlaceReview
import com.example.model.PlaceWithScore
import com.example.model.PlacesSource
import com.example.model.PlacesViewState
import com.example.model.StudyPlace
import com.example.model.StudySubject
import com.example.model.UserProfile
import com.example.model.ValidationRules
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

private fun generateSessionToken(): String {
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    val suffix = (1..6).map { chars.random() }.joinToString("")
    return "tok_$suffix"
}

private fun currentUtcTimeLabel(): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date())
}

data class TimerUiState(
    val selectedSubjectId: String = "",
    val selectedSubjectName: String = "",
    val durationMins: Int = 45,
    val isCustomMode: Boolean = false,
    val customInput: String = "30",
    val customInputError: String? = null,
    val remainingSeconds: Int = 45 * 60,
    val isRunning: Boolean = false,
    val hasStarted: Boolean = false,
    val bonusForfeited: Boolean = false,
    val clockTamperDetected: Boolean = false,
    val lockBreakWarnings: Int = 0,
    val lastViolationMessage: String? = null,
    val focusLockDialogOpen: Boolean = false,
    val sessionToken: String = generateSessionToken(),
    val lastSyncUtc: String = currentUtcTimeLabel(),
    val completionBanner: CompletionBanner? = null,
) {
    val isFocusLockActive: Boolean get() = hasStarted
}

data class CompletionBanner(
    val xpEarned: Int,
    val subject: String,
    val durationMins: Int,
)

data class PlacesUiState(
    val searchQuery: String = "",
    val activeCategory: PlaceCategory? = null,
    val filterOpenNow: Boolean = false,
    val filterWifi: Boolean = false,
    val filterOutlets: Boolean = false,
    val filterQuiet: Boolean = false,
    val isMapView: Boolean = false,
    val viewState: PlacesViewState = PlacesViewState.NORMAL,
    val isLocating: Boolean = false,
    val isFetchingPlaces: Boolean = false,
    val gpsActive: Boolean = false,
    val permissionPermanentlyDenied: Boolean = false,
    val locationError: String? = null,
    val placesApiNotice: String? = null,
    val placesSource: PlacesSource = PlacesSource.CACHED_FALLBACK,
    val userLat: Double? = null,
    val userLng: Double? = null,
    val gpsStatusLabel: String = "Location Off",
    val selectedMapPinId: String = IslamabadStudyData.ISLAMABAD_STUDY_PLACES.first().id,
    val placesCatalog: List<StudyPlace> = IslamabadStudyData.ISLAMABAD_STUDY_PLACES,
)

data class NavigationUiState(
    val activeTab: AppTab = AppTab.HOME,
    val placeModeDetails: Boolean = true,
    val reviewManagementOpen: Boolean = false,
    val subjectsOpen: Boolean = false,
    val selectedPlace: StudyPlace = IslamabadStudyData.ISLAMABAD_STUDY_PLACES.first(),
    val selectedPlaceDistanceKm: Double = IslamabadStudyData.ISLAMABAD_STUDY_PLACES.first().defaultDistanceKm,
    val activeStudySpot: StudyPlace = IslamabadStudyData.ISLAMABAD_STUDY_PLACES.last(),
)

class MainViewModel(
    private val repository: BeatTheScrollRepository,
    val currentUserId: String,
    val isDemoMode: Boolean,
    initialDisplayName: String,
    initialEmail: String,
    initialPhotoUrl: String?,
    private val placesApiService: PlacesApiService = PlacesApiService(),
) : ViewModel() {

    private val _navState = MutableStateFlow(NavigationUiState())
    val navState: StateFlow<NavigationUiState> = _navState.asStateFlow()

    private val _timerState = MutableStateFlow(TimerUiState())
    val timerState: StateFlow<TimerUiState> = _timerState.asStateFlow()

    private val _placesState = MutableStateFlow(PlacesUiState())
    val placesState: StateFlow<PlacesUiState> = _placesState.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // Demo-only local state (never touches Firestore)
    private val _demoProfile = MutableStateFlow(
        IslamabadStudyData.createInitialProfile(
            uid = currentUserId,
            displayName = initialDisplayName,
            email = initialEmail,
            photoUrl = initialPhotoUrl,
        ),
    )
    private val _demoSessions = MutableStateFlow<List<FocusSession>>(emptyList())
    private val _demoSubjects = MutableStateFlow<List<StudySubject>>(emptyList())
    private val _subjectsRefreshTick = MutableStateFlow(0)
    private val _demoFavourites = MutableStateFlow<List<FavouritePlace>>(emptyList())
    private val _demoReviewsByPlace = MutableStateFlow<Map<String, List<PlaceReview>>>(emptyMap())
    private val _moderationReviewsState = MutableStateFlow<UiState<List<PlaceReview>>>(UiState.Loading)
    val moderationReviewsState: StateFlow<UiState<List<PlaceReview>>> = _moderationReviewsState.asStateFlow()

    private val claimedSessionTokens = mutableSetOf<String>()
    private var timerJob: Job? = null
    private var placesFetchJob: Job? = null
    private var moderationFetchJob: Job? = null

    val profileState: StateFlow<UiState<UserProfile>> = if (isDemoMode) {
        _demoProfile
            .map<UserProfile, UiState<UserProfile>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        repository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile>> { loaded ->
                UiState.Success(
                    loaded ?: IslamabadStudyData.createInitialProfile(
                        uid = currentUserId,
                        displayName = initialDisplayName,
                        email = initialEmail,
                        photoUrl = initialPhotoUrl,
                    ),
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                logWarn("Error observing profile (${rootError.javaClass.simpleName})")
                emit(UiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val sessionsState: StateFlow<UiState<List<FocusSession>>> = if (isDemoMode) {
        _demoSessions
            .map<List<FocusSession>, UiState<List<FocusSession>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        repository.observeSessions(currentUserId)
            .map<List<FocusSession>, UiState<List<FocusSession>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                logWarn("Error observing sessions (${rootError.javaClass.simpleName})")
                emit(UiState.Error(rootError.message ?: "Failed to load focus sessions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val subjectsState: StateFlow<UiState<List<StudySubject>>> = if (isDemoMode) {
        _demoSubjects
            .map<List<StudySubject>, UiState<List<StudySubject>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        _subjectsRefreshTick
            .flatMapLatest {
                repository.observeSubjects(currentUserId)
                    .map<List<StudySubject>, UiState<List<StudySubject>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        logWarn("Error observing subjects (${rootError.javaClass.simpleName})")
                        emit(UiState.Error(rootError.message ?: "Failed to load subjects"))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val favouritesState: StateFlow<UiState<List<FavouritePlace>>> = if (isDemoMode) {
        _demoFavourites
            .map<List<FavouritePlace>, UiState<List<FavouritePlace>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        repository.observeFavourites(currentUserId)
            .map<List<FavouritePlace>, UiState<List<FavouritePlace>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                logWarn("Error observing favourites (${rootError.javaClass.simpleName})")
                emit(UiState.Error(rootError.message ?: "Failed to load favourites"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val reviewsState: StateFlow<UiState<List<PlaceReview>>> = if (isDemoMode) {
        combine(_navState, _demoReviewsByPlace) { nav, map ->
            val list = map[nav.selectedPlace.id].orEmpty()
            UiState.Success(list)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        _navState
            .map { it.selectedPlace.id }
            .flatMapLatest { placeId ->
                repository.observeReviews(placeId)
                    .map<List<PlaceReview>, UiState<List<PlaceReview>>> { live ->
                        UiState.Success(live)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        logWarn("Error observing reviews (${rootError.javaClass.simpleName})")
                        emit(UiState.Error(rootError.message ?: "Failed to load reviews"))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val scoredPlaces: StateFlow<List<PlaceWithScore>> = _placesState
        .map { st ->
            val refLat = st.userLat ?: IslamabadStudyData.DEFAULT_ISB_LAT
            val refLng = st.userLng ?: IslamabadStudyData.DEFAULT_ISB_LNG
            st.placesCatalog.map { place ->
                val dist = IslamabadStudyData.haversineKm(refLat, refLng, place.lat, place.lng)
                val metrics = IslamabadStudyData.computeSuggestionScore(place, dist)
                PlaceWithScore(
                    place = place,
                    distanceKm = dist,
                    suggestionScore = metrics.score,
                    suggestionReasons = metrics.reasons,
                )
            }.sortedBy { it.distanceKm }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialScoredPlaces(),
        )

    val filteredPlaces: StateFlow<List<PlaceWithScore>> = combine(_placesState, scoredPlaces) { st, allScored ->
        val query = st.searchQuery.trim().lowercase(Locale.US)
        allScored.filter { (place, _, _, _) ->
            val catMatch = st.activeCategory == null || place.category == st.activeCategory
            val openMatch = !st.filterOpenNow || place.isOpenNow
            val wifiMatch = !st.filterWifi || place.hasWifi
            val outletsMatch = !st.filterOutlets || place.hasPowerOutlets
            val quietMatch = !st.filterQuiet || place.isQuiet
            val textMatch = query.isEmpty() ||
                place.name.lowercase(Locale.US).contains(query) ||
                place.sector.lowercase(Locale.US).contains(query) ||
                place.address.lowercase(Locale.US).contains(query) ||
                place.amenities.lowercase(Locale.US).contains(query) ||
                place.categoryLabel.lowercase(Locale.US).contains(query)
            catMatch && openMatch && wifiMatch && outletsMatch && quietMatch && textMatch
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialScoredPlaces(),
    )

    val topSuggestedPlace: StateFlow<PlaceWithScore?> = combine(filteredPlaces, scoredPlaces) { filtered, allScored ->
        val pool = filtered.ifEmpty { allScored }
        pool.maxWithOrNull(
            compareBy<PlaceWithScore> { it.suggestionScore }
                .thenByDescending { -it.distanceKm },
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialScoredPlaces().maxByOrNull { it.suggestionScore },
    )

    init {
        if (!isDemoMode) {
            viewModelScope.launch {
                val res = repository.ensureUserWorkspace(
                    uid = currentUserId,
                    displayName = initialDisplayName,
                    email = initialEmail,
                    photoUrl = initialPhotoUrl,
                )
                res.onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to sync workspace"
                }
            }
        }
        // Sync active timer subject selection whenever Firestore subjects change
        viewModelScope.launch {
            subjectsState.collect { state ->
                if (state is UiState.Success) {
                    val subjects = state.data
                    _timerState.update { current ->
                        if (subjects.isEmpty()) {
                            current.copy(selectedSubjectId = "", selectedSubjectName = "")
                        } else {
                            val matching = subjects.firstOrNull { it.id == current.selectedSubjectId }
                            val target = matching ?: subjects.first()
                            current.copy(
                                selectedSubjectId = target.id,
                                selectedSubjectName = target.name,
                            )
                        }
                    }
                }
            }
        }
        // Populate nearby study spots around default coordinates right away;
        // live GPS coordinates will automatically refresh when resolved.
        refreshNearbyPlaces(IslamabadStudyData.DEFAULT_ISB_LAT, IslamabadStudyData.DEFAULT_ISB_LNG)
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun blockExitIfLocked(reason: String? = null): Boolean {
        val current = _timerState.value
        if (!current.isFocusLockActive) return false
        _timerState.update {
            it.copy(
                focusLockDialogOpen = true,
                lastViolationMessage = reason ?: it.lastViolationMessage,
            )
        }
        return true
    }

    fun onLockedExitAttempt(
        reason: String = "Session Locked — Complete your focus session to exit freely.",
    ) {
        if (!_timerState.value.isFocusLockActive) return
        _timerState.update {
            it.copy(
                lockBreakWarnings = it.lockBreakWarnings + 1,
                focusLockDialogOpen = true,
                lastViolationMessage = reason,
            )
        }
    }

    fun dismissFocusLockDialog() {
        _timerState.update { it.copy(focusLockDialogOpen = false) }
    }

    fun selectTab(tab: AppTab) {
        if (tab != AppTab.TIMER && blockExitIfLocked("Finish or forfeit your active focus session before leaving the Timer.")) {
            return
        }
        _navState.update {
            it.copy(
                activeTab = tab,
                reviewManagementOpen = false,
                subjectsOpen = false,
                placeModeDetails = if (tab == AppTab.FAVOURITES) false else it.placeModeDetails,
            )
        }
    }

    fun setSubjectsOpen(open: Boolean) {
        if (open && blockExitIfLocked("Finish or forfeit your active focus session before editing subjects.")) {
            return
        }
        _navState.update {
            it.copy(
                subjectsOpen = open,
                reviewManagementOpen = false,
            )
        }
    }

    fun setReviewManagementOpen(open: Boolean) {
        if (open && blockExitIfLocked("Finish or forfeit your active focus session before viewing reviews.")) {
            return
        }
        _navState.update {
            it.copy(
                reviewManagementOpen = open,
                subjectsOpen = false,
            )
        }
        if (open) {
            loadModerationReviews()
        }
    }

    fun loadModerationReviews() {
        moderationFetchJob?.cancel()
        if (isDemoMode) {
            val allDemo = _demoReviewsByPlace.value.values.flatten()
            _moderationReviewsState.value = UiState.Success(allDemo)
            return
        }
        moderationFetchJob = viewModelScope.launch {
            _moderationReviewsState.value = UiState.Loading
            val placeIds = (_placesState.value.placesCatalog.map { it.id } +
                IslamabadStudyData.ISLAMABAD_STUDY_PLACES.map { it.id }).distinct()
            repository.fetchCatalogReviews(placeIds)
                .onSuccess { liveReviews ->
                    _moderationReviewsState.value = UiState.Success(liveReviews)
                }
                .onFailure { err ->
                    _moderationReviewsState.value = UiState.Error(
                        err.localizedMessage ?: "Unable to load student reviews right now.",
                    )
                }
        }
    }

    fun jumpToTimer(presetMins: Int? = null) {
        if (presetMins != null && !_timerState.value.isFocusLockActive) {
            val isPreset = IslamabadStudyData.PRESET_MINUTES.contains(presetMins)
            _timerState.update {
                it.copy(
                    durationMins = presetMins,
                    remainingSeconds = presetMins * 60,
                    isCustomMode = !isPreset,
                    customInput = if (!isPreset) presetMins.toString() else it.customInput,
                    bonusForfeited = false,
                    clockTamperDetected = false,
                    lockBreakWarnings = 0,
                    lastViolationMessage = null,
                    focusLockDialogOpen = false,
                    completionBanner = null,
                )
            }
        }
        _navState.update {
            it.copy(
                activeTab = AppTab.TIMER,
                reviewManagementOpen = false,
                subjectsOpen = false,
            )
        }
    }

    fun openPlaceDetails(place: StudyPlace, distanceKm: Double) {
        if (blockExitIfLocked()) return
        _navState.update {
            it.copy(
                selectedPlace = place,
                selectedPlaceDistanceKm = distanceKm,
                placeModeDetails = true,
                reviewManagementOpen = false,
                subjectsOpen = false,
                activeTab = AppTab.FAVOURITES,
            )
        }
    }

    fun setPlaceModeDetails(details: Boolean) {
        if (blockExitIfLocked()) return
        _navState.update {
            it.copy(
                placeModeDetails = details,
                reviewManagementOpen = false,
                subjectsOpen = false,
            )
        }
    }

    fun selectActiveStudySpot(place: StudyPlace, navigateToTimer: Boolean = false) {
        if (_timerState.value.isFocusLockActive && !navigateToTimer) {
            blockExitIfLocked("Cannot change study spot while Focus Lock is active.")
            return
        }
        _navState.update {
            it.copy(
                activeStudySpot = place,
                reviewManagementOpen = false,
                subjectsOpen = false,
                activeTab = if (navigateToTimer) AppTab.TIMER else it.activeTab,
            )
        }
        if (navigateToTimer) {
            _timerState.update { it.copy(completionBanner = null) }
        }
    }

    fun resolvePlaceForFavourite(fav: FavouritePlace): StudyPlace {
        return IslamabadStudyData.resolvePlaceForFavourite(fav, _placesState.value.placesCatalog)
    }

    fun computeLiveDistanceKm(place: StudyPlace): Double {
        val st = _placesState.value
        val refLat = st.userLat ?: IslamabadStudyData.DEFAULT_ISB_LAT
        val refLng = st.userLng ?: IslamabadStudyData.DEFAULT_ISB_LNG
        return IslamabadStudyData.haversineKm(refLat, refLng, place.lat, place.lng)
    }

    fun acceptChallenge() {
        if (isDemoMode) {
            _demoProfile.update { it.copy(challengeAccepted = true) }
            return
        }
        viewModelScope.launch {
            repository.acceptChallenge(currentUserId).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not accept challenge"
            }
        }
    }

    fun updateDailyGoal(goalMins: Int) {
        val safeGoal = goalMins.coerceIn(15, 480)
        if (isDemoMode) {
            _demoProfile.update { profile ->
                val updatedBadges = IslamabadStudyData.evaluateUnlockedBadges(
                    existingBadges = profile.badges,
                    completedSessionsCount = _demoSessions.value.count { it.status == "completed" },
                    latestDurationMins = 0,
                    streakDays = profile.streakDays,
                    todayFocusMins = profile.todayFocusMins,
                    dailyGoalMins = safeGoal,
                    geofenceBonus = false,
                )
                profile.copy(dailyGoalMins = safeGoal, badges = updatedBadges)
            }
            return
        }
        viewModelScope.launch {
            repository.updateDailyGoal(currentUserId, safeGoal).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not update daily goal"
            }
        }
    }

    // --- Subjects CRUD & Selection ---
    fun retrySubjects() {
        _subjectsRefreshTick.update { it + 1 }
    }

    fun selectSubject(subject: StudySubject) {
        _timerState.update {
            it.copy(
                selectedSubjectId = subject.id,
                selectedSubjectName = subject.name,
            )
        }
    }

    fun addSubject(
        rawName: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val cleanName = rawName.trim().take(ValidationRules.MAX_SUBJECT_LEN)
        if (cleanName.isEmpty()) {
            onError("Subject name cannot be empty.")
            return
        }
        val existingSubjects = (subjectsState.value as? UiState.Success)?.data.orEmpty()
        if (existingSubjects.any { it.name.equals(cleanName, ignoreCase = true) }) {
            onError("You already have a subject named \"$cleanName\".")
            return
        }
        if (isDemoMode) {
            val newSubj = StudySubject(
                id = ValidationRules.sanitizeId("subj_${System.currentTimeMillis()}"),
                name = cleanName,
                createdAt = Timestamp.now(),
            )
            _demoSubjects.update { listOf(newSubj) + it }
            onSuccess()
            return
        }
        viewModelScope.launch {
            repository.addSubject(currentUserId, cleanName)
                .onSuccess { onSuccess() }
                .onFailure { err ->
                    onError(err.localizedMessage ?: "Failed to add subject. Check your connection.")
                }
        }
    }

    fun editSubject(
        subjectId: String,
        rawName: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val cleanName = rawName.trim().take(ValidationRules.MAX_SUBJECT_LEN)
        if (cleanName.isEmpty()) {
            onError("Subject name cannot be empty.")
            return
        }
        val existingSubjects = (subjectsState.value as? UiState.Success)?.data.orEmpty()
        if (existingSubjects.any { it.id != subjectId && it.name.equals(cleanName, ignoreCase = true) }) {
            onError("Another subject already uses \"$cleanName\".")
            return
        }
        if (isDemoMode) {
            _demoSubjects.update { list ->
                list.map { if (it.id == subjectId) it.copy(name = cleanName) else it }
            }
            onSuccess()
            return
        }
        viewModelScope.launch {
            repository.updateSubject(currentUserId, subjectId, cleanName)
                .onSuccess { onSuccess() }
                .onFailure { err ->
                    onError(err.localizedMessage ?: "Failed to update subject. Check your connection.")
                }
        }
    }

    fun deleteSubject(subjectId: String) {
        if (isDemoMode) {
            _demoSubjects.update { list -> list.filterNot { it.id == subjectId } }
            return
        }
        viewModelScope.launch {
            repository.deleteSubject(currentUserId, subjectId)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to delete subject."
                }
        }
    }

    fun selectDurationPreset(mins: Int) {
        if (_timerState.value.isFocusLockActive) return
        _timerState.update {
            it.copy(
                isCustomMode = false,
                customInputError = null,
                durationMins = mins,
                remainingSeconds = mins * 60,
                hasStarted = false,
                bonusForfeited = false,
                clockTamperDetected = false,
                lockBreakWarnings = 0,
                lastViolationMessage = null,
                focusLockDialogOpen = false,
                completionBanner = null,
            )
        }
    }

    fun enableCustomMode() {
        if (_timerState.value.isFocusLockActive) return
        _timerState.update { it.copy(isCustomMode = true) }
        applyCustomDuration(_timerState.value.customInput)
    }

    fun applyCustomDuration(raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }.take(3)
        if (_timerState.value.isFocusLockActive) return
        val parsed = digitsOnly.toIntOrNull()
        if (parsed == null || parsed !in 5..180) {
            _timerState.update {
                it.copy(
                    customInput = digitsOnly,
                    customInputError = "Enter a focus duration between 5 and 180 minutes.",
                )
            }
            return
        }
        _timerState.update {
            it.copy(
                customInput = digitsOnly,
                customInputError = null,
                durationMins = parsed,
                remainingSeconds = parsed * 60,
                hasStarted = false,
                bonusForfeited = false,
                clockTamperDetected = false,
                lockBreakWarnings = 0,
                lastViolationMessage = null,
                focusLockDialogOpen = false,
                completionBanner = null,
            )
        }
    }

    fun toggleTimerRunning() {
        val current = _timerState.value
        if (!current.isRunning) {
            if (current.isCustomMode && current.customInputError != null) {
                _errorMessage.value = current.customInputError
                return
            }
            if (current.selectedSubjectId.isBlank() || current.selectedSubjectName.isBlank()) {
                _errorMessage.value = "Please add and select a subject first before starting."
                return
            }
            _timerState.update {
                it.copy(
                    isRunning = true,
                    hasStarted = true,
                    clockTamperDetected = false,
                    focusLockDialogOpen = false,
                    completionBanner = null,
                    lastSyncUtc = currentUtcTimeLabel(),
                )
            }
            startCountdownLoop()
        } else {
            pauseTimerInternal(forfeitBonus = false)
        }
    }

    fun onAppBackgrounded() {
        val current = _timerState.value
        if (current.isFocusLockActive) {
            timerJob?.cancel()
            timerJob = null
            _timerState.update {
                it.copy(
                    isRunning = false,
                    bonusForfeited = true,
                    lockBreakWarnings = it.lockBreakWarnings + 1,
                    focusLockDialogOpen = true,
                    lastViolationMessage = "App switch / backgrounding detected at ${currentUtcTimeLabel()} UTC. Session paused & bonus XP forfeited.",
                )
            }
        }
    }

    private fun pauseTimerInternal(
        forfeitBonus: Boolean,
        tamperDetected: Boolean = false,
        violationReason: String? = null,
    ) {
        timerJob?.cancel()
        timerJob = null
        _timerState.update {
            it.copy(
                isRunning = false,
                bonusForfeited = it.bonusForfeited || forfeitBonus,
                clockTamperDetected = it.clockTamperDetected || tamperDetected,
                lockBreakWarnings = if (violationReason != null) it.lockBreakWarnings + 1 else it.lockBreakWarnings,
                focusLockDialogOpen = if (violationReason != null) true else it.focusLockDialogOpen,
                lastViolationMessage = violationReason ?: it.lastViolationMessage,
            )
        }
    }

    private fun startCountdownLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var lastWallMs = System.currentTimeMillis()
            var lastMonoNs = System.nanoTime()
            while (_timerState.value.isRunning && _timerState.value.remainingSeconds > 0) {
                delay(1000L)
                val nowWallMs = System.currentTimeMillis()
                val nowMonoNs = System.nanoTime()
                val wallDeltaMs = nowWallMs - lastWallMs
                val monoDeltaMs = (nowMonoNs - lastMonoNs) / 1_000_000L
                lastWallMs = nowWallMs
                lastMonoNs = nowMonoNs

                // Anti-cheat: monotonic time protects countdown; detect large system wall-clock shifts
                if (abs(wallDeltaMs - monoDeltaMs) > 15_000L) {
                    pauseTimerInternal(
                        forfeitBonus = true,
                        tamperDetected = true,
                        violationReason = "System clock shift detected. Timer paused and bonus XP forfeited.",
                    )
                    _errorMessage.value = "System clock change detected. Session paused and bonus forfeited."
                    break
                }

                val elapsedSecs = (monoDeltaMs / 1000L).toInt().coerceIn(1, 5)
                val next = (_timerState.value.remainingSeconds - elapsedSecs).coerceAtLeast(0)
                if (next <= 0) {
                    finishTimerBlock()
                    break
                } else {
                    _timerState.update { it.copy(remainingSeconds = next) }
                }
            }
        }
    }

    private fun finishTimerBlock() {
        timerJob?.cancel()
        timerJob = null
        val snapshot = _timerState.value
        // Anti-cheat: prevent duplicate XP claims on the same session token
        if (!claimedSessionTokens.add(snapshot.sessionToken)) {
            logWarn("Blocked duplicate session XP claim")
            return
        }

        val baseXp = snapshot.durationMins
        val geofenceApplied = !snapshot.bonusForfeited && !snapshot.clockTamperDetected
        val geofenceExtra = if (geofenceApplied) (baseXp * 0.2).roundToInt() else 0
        val totalXp = baseXp + geofenceExtra

        // Unlock Focus Lock immediately upon completion
        _timerState.update {
            it.copy(
                isRunning = false,
                hasStarted = false,
                bonusForfeited = false,
                clockTamperDetected = false,
                lockBreakWarnings = 0,
                lastViolationMessage = null,
                focusLockDialogOpen = false,
                remainingSeconds = snapshot.durationMins * 60,
                sessionToken = generateSessionToken(),
                lastSyncUtc = currentUtcTimeLabel(),
            )
        }

        val currentProfile = (profileState.value as? UiState.Success)?.data
            ?: _demoProfile.value
        val activeSpot = _navState.value.activeStudySpot
        val priorCompletedCount = (sessionsState.value as? UiState.Success)?.data
            ?.count { it.status == "completed" }
            ?: _demoSessions.value.count { it.status == "completed" }

        val subjectId = snapshot.selectedSubjectId.ifBlank { "subject" }
        val subjectName = snapshot.selectedSubjectName.ifBlank { "Focus Session" }

        if (isDemoMode) {
            val challengeHit = currentProfile.challengeAccepted &&
                !currentProfile.challengeCompleted &&
                snapshot.durationMins >= 45 &&
                geofenceApplied
            val gain = totalXp + if (challengeHit) 150 else 0
            val nextXp = currentProfile.xp + gain
            val progressUpdate = IslamabadStudyData.computeNextDailyProgress(
                currentProfile = currentProfile,
                sessionDurationMins = snapshot.durationMins,
            )
            val nextTodayMins = progressUpdate.nextTodayFocusMins
            val nextStreakDays = progressUpdate.nextStreakDays
            val (lvl, title) = ValidationRules.computeLevel(nextXp)
            val nextBadges = IslamabadStudyData.evaluateUnlockedBadges(
                existingBadges = currentProfile.badges,
                completedSessionsCount = priorCompletedCount + 1,
                latestDurationMins = snapshot.durationMins,
                streakDays = nextStreakDays,
                todayFocusMins = nextTodayMins,
                dailyGoalMins = currentProfile.dailyGoalMins,
                geofenceBonus = geofenceApplied,
            )
            _demoProfile.update {
                it.copy(
                    xp = nextXp,
                    streakDays = nextStreakDays,
                    todayFocusMins = nextTodayMins,
                    level = lvl,
                    levelTitle = title,
                    challengeCompleted = it.challengeCompleted || challengeHit,
                    badges = nextBadges,
                    updatedAt = Timestamp.now(),
                )
            }
            val newSession = FocusSession(
                id = ValidationRules.sanitizeId("sess_${System.currentTimeMillis()}"),
                userId = currentUserId,
                subjectId = subjectId,
                subjectName = subjectName,
                subject = subjectName,
                durationMins = snapshot.durationMins,
                placeId = activeSpot.id,
                placeName = activeSpot.name,
                geofenceBonus = geofenceApplied,
                xpEarned = gain,
                status = "completed",
                completedAt = Timestamp.now(),
            )
            _demoSessions.update { listOf(newSession) + it }
            _timerState.update {
                it.copy(
                    completionBanner = CompletionBanner(
                        xpEarned = gain,
                        subject = subjectName,
                        durationMins = snapshot.durationMins,
                    ),
                )
            }
        } else {
            viewModelScope.launch {
                repository.completeSession(
                    userId = currentUserId,
                    currentProfile = currentProfile,
                    completedSessionsCount = priorCompletedCount,
                    subjectId = subjectId,
                    subjectName = subjectName,
                    durationMins = snapshot.durationMins,
                    spot = activeSpot,
                    xpEarned = totalXp,
                    geofenceBonus = geofenceApplied,
                    uninterrupted = geofenceApplied,
                ).onSuccess { gain ->
                    _timerState.update {
                        it.copy(
                            completionBanner = CompletionBanner(
                                xpEarned = gain,
                                subject = subjectName,
                                durationMins = snapshot.durationMins,
                            ),
                        )
                    }
                }.onFailure { err ->
                    claimedSessionTokens.remove(snapshot.sessionToken)
                    _errorMessage.value = err.localizedMessage ?: "Failed to record session"
                }
            }
        }
    }

    fun abandonTimerSession() {
        timerJob?.cancel()
        timerJob = null
        val snapshot = _timerState.value
        _timerState.update {
            it.copy(
                isRunning = false,
                hasStarted = false,
                bonusForfeited = false,
                clockTamperDetected = false,
                lockBreakWarnings = 0,
                lastViolationMessage = null,
                focusLockDialogOpen = false,
                remainingSeconds = snapshot.durationMins * 60,
                sessionToken = generateSessionToken(),
            )
        }
        val activeSpot = _navState.value.activeStudySpot
        val subjectId = snapshot.selectedSubjectId.ifBlank { "subject" }
        val subjectName = snapshot.selectedSubjectName.ifBlank { "Focus Session" }
        if (isDemoMode) {
            val abandoned = FocusSession(
                id = ValidationRules.sanitizeId("sess_${System.currentTimeMillis()}"),
                userId = currentUserId,
                subjectId = subjectId,
                subjectName = subjectName,
                subject = subjectName,
                durationMins = snapshot.durationMins,
                placeId = activeSpot.id,
                placeName = activeSpot.name,
                geofenceBonus = false,
                xpEarned = 0,
                status = "abandoned",
                completedAt = Timestamp.now(),
            )
            _demoSessions.update { listOf(abandoned) + it }
        } else {
            viewModelScope.launch {
                repository.abandonSession(
                    userId = currentUserId,
                    subjectId = subjectId,
                    subjectName = subjectName,
                    durationMins = snapshot.durationMins,
                    spot = activeSpot,
                ).onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to record abandoned session"
                }
            }
        }
    }

    fun dismissCompletionBanner() {
        _timerState.update { it.copy(completionBanner = null) }
    }

    // --- Location & Places discovery actions ---
    fun setLocating(locating: Boolean) {
        _placesState.update {
            it.copy(
                isLocating = locating,
                locationError = if (locating) null else it.locationError,
                viewState = if (locating) PlacesViewState.LOADING else it.viewState,
            )
        }
    }

    fun updateUserLocation(lat: Double, lng: Double, label: String = "GPS Active") {
        _placesState.update {
            it.copy(
                userLat = lat,
                userLng = lng,
                gpsActive = true,
                permissionPermanentlyDenied = false,
                gpsStatusLabel = label,
                isLocating = false,
                locationError = null,
                viewState = PlacesViewState.NORMAL,
            )
        }
        refreshNearbyPlaces(lat, lng)
    }

    fun setLocationDenied(
        reason: String = "Location permission was denied or GPS is turned off. Retry GPS or pick a manual location.",
        permanentlyDenied: Boolean = false,
    ) {
        _placesState.update {
            it.copy(
                gpsActive = false,
                permissionPermanentlyDenied = permanentlyDenied,
                isLocating = false,
                isFetchingPlaces = false,
                locationError = reason,
                gpsStatusLabel = "Location Off",
                viewState = PlacesViewState.GPS_OFF,
            )
        }
    }

    fun useDefaultH12Location() {
        applyManualLocation(
            lat = IslamabadStudyData.DEFAULT_ISB_LAT,
            lng = IslamabadStudyData.DEFAULT_ISB_LNG,
            label = "H-12 Manual",
        )
    }

    fun applyManualLocation(lat: Double, lng: Double, label: String) {
        _placesState.update {
            it.copy(
                userLat = lat,
                userLng = lng,
                gpsActive = false,
                permissionPermanentlyDenied = false,
                gpsStatusLabel = label,
                isLocating = false,
                locationError = null,
                viewState = PlacesViewState.NORMAL,
            )
        }
        refreshNearbyPlaces(lat, lng)
    }

    fun refreshNearbyPlaces(
        latOverride: Double? = null,
        lngOverride: Double? = null,
    ) {
        val targetLat = latOverride ?: _placesState.value.userLat ?: IslamabadStudyData.DEFAULT_ISB_LAT
        val targetLng = lngOverride ?: _placesState.value.userLng ?: IslamabadStudyData.DEFAULT_ISB_LNG
        val targetCategory = _placesState.value.activeCategory
        placesFetchJob?.cancel()
        placesFetchJob = viewModelScope.launch {
            _placesState.update {
                it.copy(
                    isFetchingPlaces = true,
                    viewState = if (it.viewState == PlacesViewState.OFFLINE) PlacesViewState.LOADING else it.viewState,
                )
            }
            val result = placesApiService.fetchNearbyStudyPlaces(
                lat = targetLat,
                lng = targetLng,
                category = targetCategory,
            )
            val firstNearest = result.places.minByOrNull {
                IslamabadStudyData.haversineKm(targetLat, targetLng, it.lat, it.lng)
            }?.id ?: _placesState.value.selectedMapPinId

            _placesState.update {
                it.copy(
                    placesCatalog = result.places,
                    placesSource = result.source,
                    placesApiNotice = result.noticeMessage,
                    isFetchingPlaces = false,
                    viewState = if (it.viewState == PlacesViewState.LOADING) PlacesViewState.NORMAL else it.viewState,
                    selectedMapPinId = firstNearest,
                )
            }
        }
    }

    fun togglePlacesMapView(mapView: Boolean) {
        _placesState.update { it.copy(isMapView = mapView) }
    }

    fun updateSearchQuery(query: String) {
        _placesState.update {
            it.copy(
                searchQuery = query,
                viewState = if (it.viewState == PlacesViewState.EMPTY || it.viewState == PlacesViewState.GPS_OFF) {
                    PlacesViewState.NORMAL
                } else {
                    it.viewState
                },
            )
        }
    }

    fun selectCategory(category: PlaceCategory?) {
        _placesState.update {
            it.copy(activeCategory = category, viewState = PlacesViewState.NORMAL)
        }
        refreshNearbyPlaces()
    }

    fun toggleOpenNowFilter() {
        _placesState.update { it.copy(filterOpenNow = !it.filterOpenNow, viewState = PlacesViewState.NORMAL) }
    }

    fun toggleWifiFilter() {
        _placesState.update { it.copy(filterWifi = !it.filterWifi, viewState = PlacesViewState.NORMAL) }
    }

    fun toggleOutletsFilter() {
        _placesState.update { it.copy(filterOutlets = !it.filterOutlets, viewState = PlacesViewState.NORMAL) }
    }

    fun toggleQuietFilter() {
        _placesState.update { it.copy(filterQuiet = !it.filterQuiet, viewState = PlacesViewState.NORMAL) }
    }

    fun setPlacesViewState(state: PlacesViewState) {
        _placesState.update { it.copy(viewState = state) }
    }

    fun selectMapPin(placeId: String) {
        _placesState.update { it.copy(selectedMapPinId = placeId) }
    }

    fun resetPlacesFilters() {
        _placesState.update {
            it.copy(
                searchQuery = "",
                activeCategory = null,
                filterOpenNow = false,
                filterWifi = false,
                filterOutlets = false,
                filterQuiet = false,
                viewState = PlacesViewState.NORMAL,
            )
        }
    }

    // --- Favourites & Reviews ---
    fun toggleFavourite(place: StudyPlace, distanceKm: Double) {
        val currentFavs = (favouritesState.value as? UiState.Success)?.data.orEmpty()
        val isSaved = currentFavs.any { it.placeId == place.id }
        if (isDemoMode) {
            _demoFavourites.update { list ->
                if (isSaved) list.filterNot { it.placeId == place.id }
                else list + FavouritePlace(
                    id = place.id,
                    userId = currentUserId,
                    placeId = place.id,
                    placeName = place.name,
                    sector = place.sector,
                    category = place.category.wireValue,
                    rating = place.rating,
                    distanceKm = distanceKm,
                    highlight = place.highlight,
                )
            }
            return
        }
        viewModelScope.launch {
            repository.toggleFavourite(
                userId = currentUserId,
                place = place,
                distanceKm = distanceKm,
                isCurrentlySaved = isSaved,
            ).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not update saved places"
            }
        }
    }

    fun submitReview(
        placeId: String,
        rating: Int,
        comment: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: _demoProfile.value
        val safePlaceId = ValidationRules.sanitizeId(placeId)
        val cleanComment = comment.trim().take(ValidationRules.MAX_REVIEW_LEN)
        if (cleanComment.length < ValidationRules.MIN_REVIEW_LEN) {
            onError("Please write at least ${ValidationRules.MIN_REVIEW_LEN} characters before posting.")
            return
        }

        if (isDemoMode) {
            val rev = PlaceReview(
                id = ValidationRules.sanitizeId("rev_${System.currentTimeMillis()}"),
                placeId = safePlaceId,
                authorUid = currentUserId,
                authorName = "${currentProfile.displayName.take(60)} · You",
                rating = rating.coerceIn(1, 5).toDouble(),
                comment = cleanComment,
                createdAt = Timestamp.now(),
            )
            _demoReviewsByPlace.update { map ->
                val existing = map[safePlaceId].orEmpty()
                map + (safePlaceId to (listOf(rev) + existing))
            }
            onSuccess()
            return
        }

        viewModelScope.launch {
            repository.submitReview(
                userId = currentUserId,
                displayName = currentProfile.displayName,
                placeId = safePlaceId,
                rating = rating,
                comment = cleanComment,
            ).onSuccess {
                onSuccess()
            }.onFailure { err ->
                val message = err.localizedMessage ?: "Failed to post review. Check your connection."
                _errorMessage.value = message
                onError(message)
            }
        }
    }

    fun deleteReview(placeId: String, reviewId: String) {
        val safePlaceId = ValidationRules.sanitizeId(placeId)
        val safeReviewId = ValidationRules.sanitizeId(reviewId)
        if (isDemoMode) {
            _demoReviewsByPlace.update { map ->
                val existing = map[safePlaceId].orEmpty()
                map + (safePlaceId to existing.filterNot { it.id == safeReviewId })
            }
            if (_navState.value.reviewManagementOpen) {
                loadModerationReviews()
            }
            return
        }
        viewModelScope.launch {
            repository.deleteReview(safePlaceId, safeReviewId)
                .onSuccess {
                    if (_navState.value.reviewManagementOpen) {
                        loadModerationReviews()
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to delete review"
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        placesFetchJob?.cancel()
        moderationFetchJob?.cancel()
    }

    private fun logWarn(message: String) {
        try {
            Log.w(TAG, message)
        } catch (_: Throwable) {
            // Safe in pure JVM unit tests
        }
    }

    companion object {
        private const val TAG = "MainViewModel"
        private const val STOP_TIMEOUT_MS = 5000L

        private fun initialScoredPlaces(): List<PlaceWithScore> {
            return IslamabadStudyData.ISLAMABAD_STUDY_PLACES.map { place ->
                val dist = IslamabadStudyData.haversineKm(
                    IslamabadStudyData.DEFAULT_ISB_LAT,
                    IslamabadStudyData.DEFAULT_ISB_LNG,
                    place.lat,
                    place.lng,
                )
                val metrics = IslamabadStudyData.computeSuggestionScore(place, dist)
                PlaceWithScore(
                    place = place,
                    distanceKm = dist,
                    suggestionScore = metrics.score,
                    suggestionReasons = metrics.reasons,
                )
            }.sortedBy { it.distanceKm }
        }
    }
}
