# Security rules (always apply)

In every build, review, or refactor session: flag each location where a security control is
needed, even when it is outside the current task. Report it with the file and a one-line
reason. Do not let a vulnerability pass without comment.

## Secrets and keys

- Never read, print, log, or commit `keys.properties`, `google-services.json`, keystores
  (`*.jks`, `*.keystore`), tokens, or `.env` files.
- `.gitignore` protects the repo, not the APK. Anything in `BuildConfig` is compiled into the
  app and extractable. Only keys that are safe to expose and are restricted by package name
  and SHA-1 (e.g. `MAPS_API_KEY`) may live there.
- Call AI (Gemini) and payment APIs through the backend, never from the app. Payment secrets
  such as M-Pesa Daraja consumer secrets stay server-side.

## Authentication and authorization

- Never trust client-side checks. The backend verifies the Firebase ID token and enforces the
  `@must.ac.ke` / `@students.must.ac.ke` domains, `email_verified`, roles, ownership, and
  admin access on every request. The app only mirrors these rules for UX.
- uid, name, and role in DataStore are UI hints. They are editable on a rooted device and
  never grant access.
- On `401`, refresh once and retry once, then sign out. No refresh loops.
- On logout, clear Room, DataStore, and caches, and unregister the FCM token, so the next
  person on a shared phone sees nothing from the previous user.
- `Noop*` Firebase fallbacks are for debug and tests only. Release builds must fail closed,
  never silently run without auth.

## Network

- HTTPS and WSS only in release. Cleartext (`10.0.2.2`) is allowed only through a debug
  source-set `network_security_config`. Never enable `usesCleartextTraffic` globally.
- `AuthInterceptor` attaches the Firebase ID token to our backend host only, never to
  third-party requests (images, maps).
- Consider certificate pinning for the backend host (ask before adding).

## Chat and realtime

- Authenticate the STOMP CONNECT with the Firebase ID token.
- The backend must authorize each subscription to `/topic/conversation/{id}`. Changing an
  ID must not expose another user's chat (IDOR). Flag any client code that assumes otherwise.
- Cap message size and rate. Treat received message content as untrusted when rendering.
- Chat content cached in Room is plaintext on disk; state what is cached and flag anything
  sensitive.

## Payments

- The client never decides that a payment succeeded or that a user is Pro. It initiates the
  STK push via the backend and only reads status that the backend sets from the Daraja
  callback.
- Never log phone numbers, amounts tied to users, or transaction IDs.

## Storage and privacy

- Tokens and sensitive values go in the Keystore or EncryptedSharedPreferences, not plain
  DataStore or SharedPreferences.
- Set `allowBackup="false"` or define data extraction rules.
- Never log tokens, PII, or `Authorization` headers, even at DEBUG. HTTP logging must redact
  `Authorization`, and must not log request or response bodies for auth or payment calls.
- Images are re-encoded before upload so EXIF location data is dropped. Flag any upload path
  that skips this.

## Input and components

- Treat all external input as untrusted: deep link and intent parameters, notification
  payloads, API responses, user text. Validate before use.
- Use parameterized queries in Room (`@Query` with bind args). Never build SQL from strings.
- Set `android:exported` explicitly on every activity, service, receiver, and provider.
  Request the minimum permissions, at the point of use.
- Notification `PendingIntent`s use `FLAG_IMMUTABLE`, and their deep-link targets are
  validated. Hide chat content on the lock screen.
- Camera capture goes through `FileProvider`; delete voice notes from cache after upload.
- Validate uploads on the server: allowed MIME types, max size, extension vs actual content.
- WebViews (if any): disable JavaScript and file access unless required, and never load
  untrusted URLs.

## Errors and release builds

- Never show raw exception or server messages to the user. Map errors to string resources.
- Release builds: R8/minify enabled, `debuggable=false`, no debug logging.