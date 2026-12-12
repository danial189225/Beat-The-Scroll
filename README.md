# Beat The Scroll (Android)

An anti-scroll study focus and XP progression Android application built with Kotlin, Jetpack Compose, Material 3, and Firebase.

## Features
- **Authentication & Demo Workspace**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`) alongside an offline Demo Workspace mode.
- **Home Dashboard**: Daily focus goal progress ring, streak & level progression, quick timer shortcuts, daily Deep Work challenge, active badges, and recent focus sessions.
- **Anti-Scroll Focus Timer**: 25m / 45m / 60m / Custom (5–180m) countdown timer with subject tagging, active study spot geofence (+20% XP), and Strict Focus Lock that automatically pauses and forfeits the geofence bonus when leaving the app (`ON_STOP`).
- **Nearby Study Places**: Curated Islamabad study spots (libraries, study centres, and cafés) ranked by real-time Haversine distance via `FusedLocationProviderClient`, with search, category filters, interactive map pins, and view-state previews.
- **Place Details, Favourites & Reviews**: Bookmark study spots, set the active geofence study spot, and post or delete 1–5 star reviews backed by Firebase Firestore.

## Notes on Ported Architecture
- Rewritten natively from React/Vite to Kotlin + Jetpack Compose + Material 3 (`NavigationBar` on compact screens, `NavigationRail` on expanded screens).
- Replaced web email/password auth with Android Credential Manager Google Sign-In while keeping the full Demo Workspace mode.
