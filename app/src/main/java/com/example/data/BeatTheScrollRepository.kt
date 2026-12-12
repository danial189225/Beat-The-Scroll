package com.example.data

import android.content.Context
import com.example.R
import com.example.model.FavouritePlace
import com.example.model.FocusSession
import com.example.model.PlaceReview
import com.example.model.StudyPlace
import com.example.model.StudySubject
import com.example.model.UserProfile
import com.example.model.ValidationRules
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BeatTheScrollRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserWorkspace(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?,
    ): Result<UserProfile> {
        val userPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user changed; refusing cross-user workspace init." }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val starter = IslamabadStudyData.createInitialProfile(
                    uid = uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = photoUrl,
                )
                val profilePayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to starter.displayName,
                    "email" to starter.email,
                    "xp" to starter.xp,
                    "streakDays" to starter.streakDays,
                    "level" to starter.level,
                    "levelTitle" to starter.levelTitle,
                    "dailyGoalMins" to starter.dailyGoalMins,
                    "todayFocusMins" to starter.todayFocusMins,
                    "challengeAccepted" to starter.challengeAccepted,
                    "challengeCompleted" to starter.challengeCompleted,
                    "badges" to starter.badges.take(ValidationRules.MAX_BADGES_COUNT),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                starter.photoUrl?.takeIf { it.isNotBlank() }?.let {
                    profilePayload["photoUrl"] = it.take(ValidationRules.MAX_PHOTO_URL_LEN)
                }
                userRef.set(profilePayload).await()
                Result.success(starter)
            } else {
                val loaded = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: IslamabadStudyData.createInitialProfile(uid, displayName, email, photoUrl)
                Result.success(loaded)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userPath)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeSessions(userId: String): Flow<List<FocusSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user sessions observation." }
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid).collection("sessions")
                .orderBy("completedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FocusSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeSubjects(userId: String): Flow<List<StudySubject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user subjects observation." }
        val path = "users/$uid/subjects"
        emitAll(
            db.collection("users").document(uid).collection("subjects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudySubject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun addSubject(userId: String, name: String): Result<Unit> {
        val subjectId = ValidationRules.sanitizeId("subj_${System.currentTimeMillis()}")
        val path = "users/$userId/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanName = name.trim().take(ValidationRules.MAX_SUBJECT_LEN)
            require(cleanName.isNotEmpty()) { "Subject name cannot be empty." }
            val payload = mapOf(
                "name" to cleanName,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid)
                .collection("subjects").document(subjectId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubject(userId: String, subjectId: String, name: String): Result<Unit> {
        val safeSubjectId = ValidationRules.sanitizeId(subjectId)
        val path = "users/$userId/subjects/$safeSubjectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanName = name.trim().take(ValidationRules.MAX_SUBJECT_LEN)
            require(cleanName.isNotEmpty()) { "Subject name cannot be empty." }
            db.collection("users").document(uid)
                .collection("subjects").document(safeSubjectId)
                .update(mapOf("name" to cleanName))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(userId: String, subjectId: String): Result<Unit> {
        val safeSubjectId = ValidationRules.sanitizeId(subjectId)
        val path = "users/$userId/subjects/$safeSubjectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            db.collection("users").document(uid)
                .collection("subjects").document(safeSubjectId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeFavourites(userId: String): Flow<List<FavouritePlace>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user favourites observation." }
        val path = "users/$uid/favourites"
        emitAll(
            db.collection("users").document(uid).collection("favourites")
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavouritePlace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeReviews(placeId: String): Flow<List<PlaceReview>> = flow {
        requireUserId()
        val safePlaceId = ValidationRules.sanitizeId(placeId)
        val path = "places/$safePlaceId/reviews"
        emitAll(
            db.collection("places").document(safePlaceId).collection("reviews")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PlaceReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun acceptChallenge(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            db.collection("users").document(uid).update(
                mapOf(
                    "challengeAccepted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDailyGoal(userId: String, dailyGoalMins: Int): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeGoal = dailyGoalMins.coerceIn(15, 480)
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyGoalMins" to safeGoal,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeSession(
        userId: String,
        currentProfile: UserProfile,
        completedSessionsCount: Int,
        subjectId: String,
        subjectName: String,
        durationMins: Int,
        spot: StudyPlace,
        xpEarned: Int,
        geofenceBonus: Boolean,
        uninterrupted: Boolean,
    ): Result<Int> {
        val sessionId = ValidationRules.sanitizeId("sess_${System.currentTimeMillis()}")
        var currentPath = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val challengeHit = currentProfile.challengeAccepted &&
                !currentProfile.challengeCompleted &&
                durationMins >= 45 &&
                uninterrupted
            val bonusChallengeXp = if (challengeHit) 150 else 0
            val totalXpGain = (xpEarned + bonusChallengeXp).coerceIn(0, 500)
            val safeDuration = durationMins.coerceIn(1, 180)
            val safeSubjectId = ValidationRules.sanitizeId(subjectId)
            val safeSubjectName = subjectName.trim().take(ValidationRules.MAX_SUBJECT_LEN).ifEmpty { "Focus Session" }

            val sessionPayload = mapOf(
                "userId" to uid,
                "subjectId" to safeSubjectId,
                "subjectName" to safeSubjectName,
                "subject" to safeSubjectName,
                "durationMins" to safeDuration,
                "placeId" to ValidationRules.sanitizeId(spot.id),
                "placeName" to spot.name.take(120),
                "geofenceBonus" to geofenceBonus,
                "xpEarned" to totalXpGain,
                "status" to "completed",
                "completedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .set(sessionPayload)
                .await()

            val nextXp = (currentProfile.xp + totalXpGain).coerceIn(0L, 1_000_000L)
            val progressUpdate = IslamabadStudyData.computeNextDailyProgress(
                currentProfile = currentProfile,
                sessionDurationMins = safeDuration,
            )
            val nextTodayMins = progressUpdate.nextTodayFocusMins
            val nextStreakDays = progressUpdate.nextStreakDays
            val (nextLevel, nextLevelTitle) = ValidationRules.computeLevel(nextXp)
            val nextBadges = IslamabadStudyData.evaluateUnlockedBadges(
                existingBadges = currentProfile.badges,
                completedSessionsCount = completedSessionsCount + 1,
                latestDurationMins = safeDuration,
                streakDays = nextStreakDays,
                todayFocusMins = nextTodayMins,
                dailyGoalMins = currentProfile.dailyGoalMins,
                geofenceBonus = geofenceBonus,
            )
            currentPath = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "xp" to nextXp,
                    "streakDays" to nextStreakDays,
                    "todayFocusMins" to nextTodayMins,
                    "level" to nextLevel.coerceIn(1, 500),
                    "levelTitle" to nextLevelTitle.take(60),
                    "challengeCompleted" to (currentProfile.challengeCompleted || challengeHit),
                    "badges" to nextBadges.take(ValidationRules.MAX_BADGES_COUNT),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            Result.success(totalXpGain)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun abandonSession(
        userId: String,
        subjectId: String,
        subjectName: String,
        durationMins: Int,
        spot: StudyPlace,
    ): Result<Unit> {
        val sessionId = ValidationRules.sanitizeId("sess_${System.currentTimeMillis()}")
        val path = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeDuration = durationMins.coerceIn(1, 180)
            val safeSubjectId = ValidationRules.sanitizeId(subjectId)
            val safeSubjectName = subjectName.trim().take(ValidationRules.MAX_SUBJECT_LEN).ifEmpty { "Focus Session" }
            val payload = mapOf(
                "userId" to uid,
                "subjectId" to safeSubjectId,
                "subjectName" to safeSubjectName,
                "subject" to safeSubjectName,
                "durationMins" to safeDuration,
                "placeId" to ValidationRules.sanitizeId(spot.id),
                "placeName" to spot.name.take(120),
                "geofenceBonus" to false,
                "xpEarned" to 0,
                "status" to "abandoned",
                "completedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavourite(
        userId: String,
        place: StudyPlace,
        distanceKm: Double,
        isCurrentlySaved: Boolean,
    ): Result<Unit> {
        val safePlaceId = ValidationRules.sanitizeId(place.id)
        val path = "users/$userId/favourites/$safePlaceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val favRef = db.collection("users").document(uid)
                .collection("favourites").document(safePlaceId)
            if (isCurrentlySaved) {
                favRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "placeId" to safePlaceId,
                    "placeName" to place.name.take(120).ifBlank { "Study Spot" },
                    "sector" to place.sector.take(80).ifBlank { "Local Area" },
                    "category" to place.category.wireValue,
                    "rating" to place.rating.coerceIn(0.0, 5.0),
                    "distanceKm" to distanceKm.coerceIn(0.0, 500.0),
                    "highlight" to place.highlight.take(80).ifBlank { "Study Spot" },
                    "savedAt" to FieldValue.serverTimestamp(),
                )
                favRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isCurrentlySaved) OperationType.DELETE else OperationType.CREATE,
                path,
            )
            Result.failure(e)
        }
    }

    suspend fun submitReview(
        userId: String,
        displayName: String,
        placeId: String,
        rating: Int,
        comment: String,
    ): Result<Unit> {
        val safePlaceId = ValidationRules.sanitizeId(placeId)
        val reviewId = ValidationRules.sanitizeId("rev_${System.currentTimeMillis()}")
        val path = "places/$safePlaceId/reviews/$reviewId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanComment = comment.trim().take(ValidationRules.MAX_REVIEW_LEN)
            require(cleanComment.length >= ValidationRules.MIN_REVIEW_LEN) {
                "Review must be at least ${ValidationRules.MIN_REVIEW_LEN} characters."
            }
            val safeRating = rating.coerceIn(1, 5).toDouble()
            val authorLabel = "${displayName.trim().take(60).ifEmpty { "Student" }} · You".take(80)
            val payload = mapOf(
                "placeId" to safePlaceId,
                "authorUid" to uid,
                "authorName" to authorLabel,
                "rating" to safeRating,
                "comment" to cleanComment,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("places").document(safePlaceId)
                .collection("reviews").document(reviewId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCatalogReviews(placeIds: List<String>): Result<List<PlaceReview>> {
        val safeIds = placeIds.map { ValidationRules.sanitizeId(it) }.distinct().take(15)
        val path = "places/*/reviews"
        return try {
            requireUserId()
            val allReviews = coroutineScope {
                safeIds.map { pid ->
                    async {
                        val snap = db.collection("places").document(pid).collection("reviews")
                            .limit(25)
                            .get()
                            .await()
                        snap.toObjects(
                            PlaceReview::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }.awaitAll().flatten()
            }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            Result.success(allReviews)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(placeId: String, reviewId: String): Result<Unit> {
        val safePlaceId = ValidationRules.sanitizeId(placeId)
        val safeReviewId = ValidationRules.sanitizeId(reviewId)
        val path = "places/$safePlaceId/reviews/$safeReviewId"
        return try {
            requireUserId()
            db.collection("places").document(safePlaceId)
                .collection("reviews").document(safeReviewId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
