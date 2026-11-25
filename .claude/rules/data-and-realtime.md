---
paths:
  - "**/core/**/*.kt"
  - "**/data/**/*.kt"
  - "**/di/**/*.kt"
  - "**/chat/**/*.kt"
  - "**/monetization/**/*.kt"
---

# Data, networking, and realtime rules

## Offline-first and Room

- Room (`AppDatabase`) is the single source of truth for the UI. ViewModels observe DAOs (as
  `Flow`), never network calls directly.
- Repository flow: emit cached data first, fetch from remote, write to Room. The UI updates
  from Room.
- Cache expiry: services 30 minutes (`ServiceRepositoryImpl`); messages are kept until
  explicitly deleted.
- Use explicit `Migration` objects. Never `fallbackToDestructiveMigration()` in release.
- Entity primary keys are UUID strings matching backend IDs.

## Retrofit and OkHttp

- Base URL comes from `BuildConfig.BASE_URL` per build variant (debug: emulator to
  localhost; release: HTTPS production).
- Timeouts: connect 15s, read 15s, write 15s (`NetworkModule`).
- Unwrap `ApiResponse<T>` at the repository layer and return `kotlin.Result<T>` (rethrowing
  `CancellationException`). Never expose raw `ApiResponse<T>`, `Response<T>`, or Retrofit
  exceptions to the ViewModel.
- HTTP logging only in debug, at HEADERS level with `Authorization` redacted. Never log
  bodies for auth or payment calls.

## Chat and realtime (Krossbow STOMP)

- `ChatWebSocketService` owns chat STOMP sessions (`RealtimeSyncManager` handles app-wide sync
  on `/topic/services` and `/topic/users/{uid}`). Connect when entering chat and tear down
  cleanly on exit/logout.
- Send to `/app/chat.send`; subscribe to `/topic/conversation/{conversationId}`.
- Persist every received message to Room immediately.
- Optimistic UI: show the sent message locally with a pending state, then reconcile with the
  server acknowledgment. Surface failures with a retry, not silently.
- Use WSS in release and authenticate CONNECT with the Firebase ID token (see security rules).

## Media

- Pick with `ActivityResultContracts`. Compress before upload via `ImageCompressor` (default
  max 1080px at 80% JPEG quality, which drops EXIF metadata) or `ImageUtils.compressBitmap`;
  show upload progress.
- Voice notes: `MediaRecorder`, max 2 minutes, saved to app cache, deleted after upload.

## Notifications (FCM)

- On a new token, `PUT /api/v1/users/fcm-token` (and `DELETE /api/v1/users/fcm-token` on
  logout). Register notification channels in `HustleHubApp.onCreate()`.
- Notification taps deep-link through the Navigation 3 backstack, with the target validated.

## Payments (M-Pesa)

- Initiate STK push via the backend. Poll status with a timeout and backoff. The backend's
  status is final; the client never marks a payment or subscription as successful itself.
