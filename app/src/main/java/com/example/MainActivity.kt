package com.example

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutWithCleanup
import com.example.data.BeatTheScrollRepository
import com.example.data.IslamabadStudyData
import com.example.model.AppTab
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LoginWelcomeScreen
import com.example.ui.screens.MySubjectsScreen
import com.example.ui.screens.NavigationShell
import com.example.ui.screens.NearbyStudyPlacesScreen
import com.example.ui.screens.PlaceDetailsFavouritesScreen
import com.example.ui.screens.ProgressRewardsScreen
import com.example.ui.screens.ReviewManagementScreen
import com.example.ui.theme.BeatTheScrollTheme
import com.example.ui.theme.LocalExtendedColors
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BeatTheScrollTheme {
                AppNavigation()
            }
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var isDemoMode by rememberSaveable { mutableStateOf(false) }
    var userSignedOutExplicitly by rememberSaveable { mutableStateOf(false) }

    val user = currentUser
    LaunchedEffect(user) {
        if (user != null) {
            isDemoMode = false
        }
    }

    if (user == null && !isDemoMode) {
        LoginWelcomeScreen(
            allowAutoSignIn = !userSignedOutExplicitly,
            onAuthSuccess = { userSignedOutExplicitly = false },
            onContinueDemo = {
                isDemoMode = true
            },
        )
    } else {
        val sessionKey = user?.uid ?: "demo-student"
        val displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Guest Student"
        val email = user?.email?.takeIf { it.isNotBlank() } ?: "guest@beatthescroll.app"
        val photoUrl = user?.photoUrl?.toString()

        key(sessionKey) {
            AuthenticatedWorkspace(
                sessionKey = sessionKey,
                isDemoMode = user == null,
                displayName = displayName,
                email = email,
                photoUrl = photoUrl,
                onOpenAuth = {
                    userSignedOutExplicitly = true
                    isDemoMode = false
                },
                onSignedOut = {
                    userSignedOutExplicitly = true
                    isDemoMode = false
                },
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    sessionKey: String,
    isDemoMode: Boolean,
    displayName: String,
    email: String,
    photoUrl: String?,
    onOpenAuth: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MainViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = BeatTheScrollRepository(db),
                    currentUserId = sessionKey,
                    isDemoMode = isDemoMode,
                    initialDisplayName = displayName,
                    initialEmail = email,
                    initialPhotoUrl = photoUrl,
                )
            }
        },
    )

    val navState by viewModel.navState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val placesState by viewModel.placesState.collectAsStateWithLifecycle()
    val scoredPlaces by viewModel.scoredPlaces.collectAsStateWithLifecycle()
    val filteredPlaces by viewModel.filteredPlaces.collectAsStateWithLifecycle()
    val topSuggestedPlace by viewModel.topSuggestedPlace.collectAsStateWithLifecycle()
    val profileUiState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsUiState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val subjectsUiState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val favouritesUiState by viewModel.favouritesState.collectAsStateWithLifecycle()
    val reviewsUiState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val moderationReviewsUiState by viewModel.moderationReviewsState.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    val hostActivity = remember(context) { context.findHostActivity() }

    // Engage Android Screen Pinning / Lock Task Mode when Focus Lock is active, release on completion/forfeit
    LaunchedEffect(timerState.isFocusLockActive) {
        if (timerState.isFocusLockActive) {
            engageSystemLockTask(hostActivity)
        } else {
            releaseSystemLockTask(hostActivity)
        }
    }

    // Strict Focus Lock: detect app-switching/backgrounding (ignoring configuration changes)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, hostActivity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && hostActivity?.isChangingConfigurations != true) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    // Focus Lock intercepts system Back while active and forces Session Locked modal
    BackHandler(enabled = timerState.isFocusLockActive) {
        viewModel.onLockedExitAttempt("System back blocked — Complete your focus session to exit freely.")
    }

    // Back press on secondary tabs returns to Home when Focus Lock is NOT active
    BackHandler(
        enabled = !timerState.isFocusLockActive &&
            !navState.reviewManagementOpen &&
            !navState.subjectsOpen &&
            navState.activeTab != AppTab.HOME &&
            navState.activeTab != AppTab.FAVOURITES,
    ) {
        viewModel.selectTab(AppTab.HOME)
    }

    val fallbackProfile = remember(sessionKey, displayName, email, photoUrl) {
        IslamabadStudyData.createInitialProfile(sessionKey, displayName, email, photoUrl)
    }
    val profile = (profileUiState as? UiState.Success)?.data ?: fallbackProfile
    val sessions = (sessionsUiState as? UiState.Success)?.data.orEmpty()
    val favourites = (favouritesUiState as? UiState.Success)?.data.orEmpty()
    val reviews = (reviewsUiState as? UiState.Success)?.data.orEmpty()
    val placeSyncError = (favouritesUiState as? UiState.Error)?.message
        ?: (reviewsUiState as? UiState.Error)?.message

    val handleSignOut: () -> Unit = {
        if (!viewModel.blockExitIfLocked("Complete or forfeit your active focus session before signing out.")) {
            if (isDemoMode) {
                onSignedOut()
            } else {
                signOutWithCleanup(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut,
                )
            }
        }
    }

    val handleOpenAuth: () -> Unit = {
        if (!viewModel.blockExitIfLocked("Complete or forfeit your active focus session before switching accounts.")) {
            onOpenAuth()
        }
    }

    NavigationShell(
        activeTab = navState.activeTab,
        onSelectTab = viewModel::selectTab,
        profile = profile,
        activeStudySpot = navState.activeStudySpot,
        isDemoMode = isDemoMode,
        isFocusLockActive = timerState.isFocusLockActive,
        snackbarHostState = snackbarHostState,
        onSignOut = handleSignOut,
        onOpenAuth = handleOpenAuth,
    ) { contentModifier ->
        when (val pState = profileUiState) {
            is UiState.Loading -> {
                Box(
                    modifier = contentModifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = contentModifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text = pState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (navState.subjectsOpen) {
                    MySubjectsScreen(
                        subjectsState = subjectsUiState,
                        onAddSubject = viewModel::addSubject,
                        onEditSubject = viewModel::editSubject,
                        onDeleteSubject = viewModel::deleteSubject,
                        onRetry = viewModel::retrySubjects,
                        onBack = { viewModel.setSubjectsOpen(false) },
                        modifier = contentModifier,
                    )
                } else if (navState.reviewManagementOpen) {
                    ReviewManagementScreen(
                        reviewsState = moderationReviewsUiState,
                        knownPlaces = placesState.placesCatalog,
                        currentUserId = sessionKey,
                        onRetry = viewModel::loadModerationReviews,
                        onDeleteReview = viewModel::deleteReview,
                        onOpenPlaceDetails = { place ->
                            viewModel.openPlaceDetails(
                                place = place,
                                distanceKm = viewModel.computeLiveDistanceKm(place),
                            )
                        },
                        onBack = { viewModel.setReviewManagementOpen(false) },
                        modifier = contentModifier,
                    )
                } else {
                    val subjectCount = (subjectsUiState as? UiState.Success)?.data?.size ?: 0
                    when (navState.activeTab) {
                        AppTab.HOME -> HomeDashboardScreen(
                            profile = profile,
                            sessions = sessions,
                            nearbyCount = scoredPlaces.size,
                            subjectCount = subjectCount,
                            activeStudySpot = navState.activeStudySpot,
                            isDemoMode = isDemoMode,
                            onJumpToTimer = viewModel::jumpToTimer,
                            onOpenPlaces = { viewModel.selectTab(AppTab.PLACES) },
                            onOpenRewards = { viewModel.selectTab(AppTab.REWARDS) },
                            onOpenMySubjects = { viewModel.setSubjectsOpen(true) },
                            onAcceptChallenge = viewModel::acceptChallenge,
                            onOpenAuth = handleOpenAuth,
                            onSignOut = handleSignOut,
                            modifier = contentModifier,
                        )

                        AppTab.TIMER -> FocusTimerScreen(
                            xp = profile.xp,
                            timerState = timerState,
                            subjectsUiState = subjectsUiState,
                            activeStudySpot = navState.activeStudySpot,
                            allSpots = scoredPlaces.map { it.place },
                            challengeAccepted = profile.challengeAccepted && !profile.challengeCompleted,
                            onSelectStudySpot = { spot -> viewModel.selectActiveStudySpot(spot, navigateToTimer = false) },
                            onSelectSubject = viewModel::selectSubject,
                            onOpenMySubjects = { viewModel.setSubjectsOpen(true) },
                            onRetrySubjects = viewModel::retrySubjects,
                            onSelectPreset = viewModel::selectDurationPreset,
                            onEnableCustom = viewModel::enableCustomMode,
                            onApplyCustom = viewModel::applyCustomDuration,
                            onToggleRunning = viewModel::toggleTimerRunning,
                            onConfirmAbandon = viewModel::abandonTimerSession,
                            onDismissBanner = viewModel::dismissCompletionBanner,
                            modifier = contentModifier,
                        )

                        AppTab.REWARDS -> ProgressRewardsScreen(
                            profile = profile,
                            sessions = sessions,
                            onUpdateDailyGoal = viewModel::updateDailyGoal,
                            onAcceptChallenge = viewModel::acceptChallenge,
                            onJumpToTimer = viewModel::jumpToTimer,
                            onOpenReviewManagement = { viewModel.setReviewManagementOpen(true) },
                            modifier = contentModifier,
                        )

                        AppTab.PLACES -> NearbyStudyPlacesScreen(
                            placesState = placesState,
                            filteredPlaces = filteredPlaces,
                            topSuggestedPlace = topSuggestedPlace,
                            favouriteIds = favourites.map { it.placeId }.toSet(),
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategory,
                            onToggleOpenNow = viewModel::toggleOpenNowFilter,
                            onToggleWifi = viewModel::toggleWifiFilter,
                            onToggleOutlets = viewModel::toggleOutletsFilter,
                            onToggleQuiet = viewModel::toggleQuietFilter,
                            onSelectViewState = viewModel::setPlacesViewState,
                            onSetLocating = viewModel::setLocating,
                            onLocationResolved = viewModel::updateUserLocation,
                            onLocationDenied = viewModel::setLocationDenied,
                            onApplyManualLocation = viewModel::applyManualLocation,
                            onRefreshPlaces = { viewModel.refreshNearbyPlaces() },
                            onResetFilters = viewModel::resetPlacesFilters,
                            onSelectMapPin = viewModel::selectMapPin,
                            onToggleMapView = viewModel::togglePlacesMapView,
                            onSelectPlace = viewModel::openPlaceDetails,
                            onStartFocusAtPlace = { place ->
                                viewModel.selectActiveStudySpot(place, navigateToTimer = true)
                            },
                            onToggleFavourite = viewModel::toggleFavourite,
                            modifier = contentModifier,
                        )

                        AppTab.FAVOURITES -> PlaceDetailsFavouritesScreen(
                            isDetailsMode = navState.placeModeDetails,
                            onModeChange = viewModel::setPlaceModeDetails,
                            selectedPlace = navState.selectedPlace,
                            distanceKm = navState.selectedPlaceDistanceKm,
                            favourites = favourites,
                            reviews = reviews,
                            syncErrorMessage = placeSyncError,
                            userEmail = profile.email,
                            currentUserId = sessionKey,
                            activeStudySpotId = navState.activeStudySpot.id,
                            resolveFavouritePlace = viewModel::resolvePlaceForFavourite,
                            computeLiveDistance = viewModel::computeLiveDistanceKm,
                            onBackToPlaces = { viewModel.selectTab(AppTab.PLACES) },
                            onSelectPlaceFromFavs = viewModel::openPlaceDetails,
                            onToggleFavourite = viewModel::toggleFavourite,
                            onSubmitReview = viewModel::submitReview,
                            onDeleteReview = viewModel::deleteReview,
                            onSetActiveStudySpot = { place ->
                                viewModel.selectActiveStudySpot(place, navigateToTimer = true)
                            },
                            onOpenReviewManagement = { viewModel.setReviewManagementOpen(true) },
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    // Focus Lock Intercept Modal & Explicit Forfeit Confirmation
    var forfeitConfirmOpen by remember { mutableStateOf(false) }
    LaunchedEffect(timerState.isFocusLockActive) {
        if (!timerState.isFocusLockActive) {
            forfeitConfirmOpen = false
        }
    }

    if (timerState.isFocusLockActive && timerState.focusLockDialogOpen && !forfeitConfirmOpen) {
        val extendedColors = LocalExtendedColors.current
        val remMins = timerState.remainingSeconds / 60
        val remSecs = timerState.remainingSeconds % 60
        val remLabel = String.format(Locale.US, "%02d:%02d", remMins, remSecs)

        AlertDialog(
            onDismissRequest = viewModel::dismissFocusLockDialog,
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = "Session Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Complete your focus session to exit freely.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Remaining: $remLabel · Subject: ${timerState.selectedSubjectName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!timerState.lastViolationMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extendedColors.amberContainer,
                        ) {
                            Text(
                                text = "${timerState.lastViolationMessage} (Warnings: ${timerState.lockBreakWarnings})",
                                style = MaterialTheme.typography.bodySmall,
                                color = extendedColors.onAmberContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissFocusLockDialog()
                        if (!timerState.isRunning) {
                            viewModel.toggleTimerRunning()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lock_keep_focusing_button"),
                ) {
                    Text(
                        text = if (timerState.isRunning) "Keep Focusing" else "Resume Focusing",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { forfeitConfirmOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lock_request_forfeit_button"),
                ) {
                    Text("Forfeit / End Early", style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }

    if (timerState.isFocusLockActive && forfeitConfirmOpen) {
        val extendedColors = LocalExtendedColors.current
        AlertDialog(
            onDismissRequest = { forfeitConfirmOpen = false },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = extendedColors.amber,
                )
            },
            title = {
                Text(
                    text = "Confirm Forfeit?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = "Forfeiting now discards all XP for this session, marks it abandoned, and unlocks Focus Lock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        forfeitConfirmOpen = false
                        viewModel.abandonTimerSession()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lock_confirm_forfeit_button"),
                ) {
                    Text("Forfeit & Unlock", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                Button(
                    onClick = { forfeitConfirmOpen = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Keep Focusing", style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private fun engageSystemLockTask(activity: Activity?) {
    if (activity == null || activity.isFinishing || activity.isDestroyed) return
    try {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am?.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
            activity.startLockTask()
        }
    } catch (e: Exception) {
        Log.w("FocusLock", "Screen pinning startLockTask unavailable: ${e.message}")
    }
}

private fun releaseSystemLockTask(activity: Activity?) {
    if (activity == null || activity.isDestroyed) return
    try {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null && am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) {
            activity.stopLockTask()
        }
    } catch (e: Exception) {
        Log.w("FocusLock", "Screen pinning stopLockTask warning: ${e.message}")
    }
}
