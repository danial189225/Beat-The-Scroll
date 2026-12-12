# Security Specification — BEAT THE SCROLL

## 1. Data Invariants

1. **PII Isolation**: User profile documents at `/users/{userId}` contain `email` and are strictly readable and writable only by the authenticated owner (`request.auth.uid == userId`). Blanket `list` queries on `/users` are denied.
2. **Owner-Bound Subcollections**: `/users/{userId}/sessions/{sessionId}` and `/users/{userId}/favourites/{placeId}` require `request.auth.uid == userId`, matching `userId` in payload, and parent user document existence on create.
3. **Immutable Audit Fields**: `uid`, `userId`, `createdAt`, `authorUid`, and `placeId` cannot be mutated after creation.
4. **Server Timestamps**: `createdAt`, `updatedAt`, `completedAt`, and `savedAt` must equal `request.time`.
5. **Bounded Arrays & Strings**: `badges` array size is capped at 10 with string type validation; all string fields have explicit `.size()` bounds; all IDs match `^[a-zA-Z0-9_\\-]+$` and `<= 128` chars.
6. **Review Integrity**: `/places/{placeId}/reviews/{reviewId}` contains no PII, enforces `rating` in `1..5`, `comment` length `10..500`, `authorUid == request.auth.uid`, and `placeId == placeId`.

## 2. The "Dirty Dozen" Attack Payloads (All Must Return PERMISSION_DENIED)

1. Unauthenticated read of `/users/user123` -> Denied (`isSignedIn()` fails).
2. Cross-user read of `/users/otherUser` by `user123` -> Denied (`isOwner(userId)` fails).
3. Cross-user list of `/users` -> Denied (`allow list: if false`).
4. Shadow field injection on `/users/user123` create (`{ ..., isAdmin: true }`) -> Denied (`keys().hasOnly(...)` fails).
5. Client-forged `createdAt` timestamp on `/users/user123` -> Denied (`createdAt == request.time` fails).
6. Oversized `displayName` (> 80 chars) on `/users/user123` -> Denied (`size() <= 80` fails).
7. Unbounded `badges` array (> 10 entries) or non-string element -> Denied (`badges.size() <= 10` / type guard fails).
8. Malformed document ID poisoning (`/users/user123/sessions/bad$id!!`) -> Denied (`isValidId(sessionId)` fails).
9. Spoofing `authorUid` on `/places/nust-central-library/reviews/rev1` -> Denied (`authorUid == request.auth.uid` fails).
10. Review `comment` shorter than 10 chars or longer than 500 chars -> Denied (`size() >= 10 && size() <= 500` fails).
11. Out-of-range review `rating` (e.g., `6` or `0`) -> Denied (`rating >= 1 && rating <= 5` fails).
12. Mutating `uid` or `createdAt` during `/users/user123` update -> Denied (`affectedKeys().hasOnly(...)` & immutability check fails).
