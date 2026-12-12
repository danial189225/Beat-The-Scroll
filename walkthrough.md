# Security Summary

- **Build & Secret Management**: Places API configuration (`PLACES_API_KEY`, `PLACES_API_PRIMARY_URL`, `PLACES_API_FALLBACK_URL`) is injected via Gradle `BuildConfig` from environment variables or an untracked `.env` file, with `.env*` excluded in `.gitignore` and only an empty commented template committed in `.env.example`. No private API keys, OAuth secrets, admin credentials, or private endpoints are hardcoded in source code or UI files.
- **Data Isolation & Account Ownership**: Every Firestore user record (`users/{uid}`, `users/{uid}/sessions/{sessionId}`, `users/{uid}/subjects/{subjectId}`, `users/{uid}/favourites/{placeId}`) is keyed by the authenticated Firebase user's `uid` and enforced server-side in `firestore.rules` via `isOwner(userId)` and `uid == userId` checks. New accounts initialize cleanly from zero (`0 XP`, `0-Day Streak`, `0 mins`, empty sessions, empty subjects, empty favourites).
- **Review Ownership & Input Bounds**: Public study spot reviews under `places/{placeId}/reviews/{reviewId}` require authentication, pin `authorUid == request.auth.uid`, enforce rating bounds (`1..5`) and comment length bounds (`10..500`), and allow deletion only by the review's author (`isReviewAuthor()`).
- **Privacy & Log Sanitization**: Error handling and authentication logs avoid emitting raw email addresses, session tokens, or exception payloads to device logs (`FirestoreErrorHandler` redacts email strings to `"[redacted]"` and logs only operation type and exception class; `GoogleAuthHelper`, `MainViewModel`, `PlacesApiService`, and `MainActivity` log non-sensitive status and exception class names only).
- **Focus Lock & Anti-Cheat Controls**: Active focus sessions track monotonic elapsed time (`System.nanoTime()`) alongside wall-clock drift detection, enforce unique one-time session completion tokens to block duplicate XP claims, engage Android Screen Pinning (`startLockTask`) and Back interception while active, and reset XP gain on early forfeit or backgrounding violations.

## PoC Verification

### 1. Cross-User & Unauthenticated Firestore Isolation
- **Vector**: An unauthenticated client or User B (`bob_456`) attempts to read/write `users/alice_123`, `users/alice_123/sessions`, `users/alice_123/subjects`, `users/alice_123/favourites`, or spoof `authorUid: "alice_123"` when creating a place review.
- **Outcome**: Blocked by `firestore.rules` (`isOwner(userId)` on all user subcollections and `request.resource.data.authorUid == request.auth.uid` on review creation). Verified in rule definitions and covered in `firestore.test.cjs` (note: live Node emulator execution requires installing `@firebase/rules-unit-testing` locally).

### 2. PII Redaction in Error Logging
- **Vector**: Triggering a Firestore failure while authenticated with an email account previously serialized `currentUser.email` and `provider.email` into `Log.e("FirestoreError", ...)`.
- **Outcome**: `FirestoreErrorHandler.kt` replaces raw email strings with `"[redacted]"` (and booleans `hasEmail` / `hasUser`), while `Log.e` prints only `operationType` and exception class name.

### 3. Duplicate XP Claim & Custom Duration Tampering
- **Vector**: Re-invoking session completion with the same `sessionToken` or entering out-of-range custom timer durations (e.g., `0`, `999`, or blank).
- **Outcome**: `MainViewModel` maintains `claimedSessionTokens` so duplicate claims for the same token are ignored, while `applyCustomDuration` enforces `5..180` minutes with inline error state (`customInputError`) and disables session start until valid.

### 4. Malformed Review Submission Recovery
- **Vector**: Submitting a short review (`< 10` characters) or experiencing a Firestore write error during submission.
- **Outcome**: Client validation (`ValidationRules.MIN_REVIEW_LEN`), repository checks, and `firestore.rules` all reject comments under 10 characters; `PlaceDetailsFavouritesScreen` receives explicit `onError` callbacks from `MainViewModel.submitReview` so the button state unlocks immediately and displays the error without discarding the user's draft.
