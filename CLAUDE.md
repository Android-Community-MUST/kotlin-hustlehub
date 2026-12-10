# CLAUDE.md

Guidance for Claude Code and other AI assistants working in this repository.
Scoped rules live in `.claude/rules/` (`compose.md`, `security.md`, `testing.md`,
`data-and-realtime.md`). This file and those rules are the single source of truth.
`.agents/rules.md` only points here; do not duplicate rules there.

## Project

**HustleHub**: native Android campus peer-to-peer service marketplace for Meru University of
Science & Technology (MUST). Only `@must.ac.ke` and `@students.must.ac.ke` emails are permitted.
That check in the app is UX only; the backend is the enforcement point.

## Commands

```bash
./gradlew installDebug                 # build + install debug APK
./gradlew assembleDebug                # assemble only
./gradlew test                         # unit tests
./gradlew test --tests "must.kdroiders.hustlehub.ui.features.auth.SignUpViewModelTest"   # one class
./gradlew connectedAndroidTest         # needs emulator + backend on localhost:8080
./gradlew ktlintCheck detekt           # lint
./gradlew ktlintFormat                 # auto-fix style
./gradlew qualityCheck                 # ktlintFormat + ktlintCheck + detekt + Android lint
```

First build: `cp keys.properties.template keys.properties`, fill in real values, and place
`google-services.json` in `app/`. Never read, print, or commit those files.

The Spring Boot backend must be running (`./gradlew bootRun` in the backend repo). The emulator
reaches it at `http://10.0.2.2:8080/api/v1/`.

## Architecture

Clean Architecture + MVVM, feature-sliced.

```
Composable Screen → ViewModel → UseCase → Repository interface
                                               ↓
                                        RepositoryImpl
                                        ├── Retrofit (remote)
                                        └── Room DAO (cache; single source of truth)
```

- Screens are `@Composable` functions with zero business logic.
- ViewModels expose `StateFlow` of a feature `*UiState` data class or sealed state interface;
  one-time events go through `Channel<*Event>`. Every screen handles loading, empty/content,
  and error states.
- Use cases are single-`invoke` classes. Skip the use case when it only forwards to a
  repository; add one when there is business logic or more than one repository.
- Repositories unwrap `ApiResponse<T>` and return `kotlin.Result<T>` (or a feature sealed
  outcome like `UploadResult`). Always rethrow `CancellationException`; a bare `runCatching`
  swallows it.
- DTOs and Room entities never leave the data layer. Map to domain models at the repository.
- No `LiveData`. `StateFlow`/`Flow` only.
- Inject dispatchers; never hardcode `Dispatchers.IO` in classes under test. No `GlobalScope`.

### Package layout

- New features go in `ui/features/<name>/{data,domain,presentation}`.
- `onboarding/`, `splash/`, and `appHilt/` are legacy placements or naming; do not copy their
  style for new code. `sharedComposables/` holds existing shared UI components (see
  `.claude/rules/compose.md`).
- `core/` is for cross-cutting concerns only (api, auth, cache, crypto, deeplink, realtime,
  telemetry, worker). Feature logic does not go there.

## Navigation

Navigation 3 (`androidx.navigation3`) only. No legacy `NavController`.

- Every route is a `@Serializable` `NavKey` in `navigation/HustleNavKeys.kt`. Add new
  destinations there.
- Pass IDs only as NavKey arguments, never complex objects. Load data in the destination
  ViewModel.
- Root backstack starts at `Splash`; `SplashViewModel` gates auth. `MainShell` hosts a nested
  `NavDisplay` for the five bottom tabs.

## Dependency Injection (Hilt)

- Every ViewModel: `@HiltViewModel` + `@Inject constructor(...)`. Inject at ViewModel level
  only, never into Composables.
- **IMPORTANT**: import `androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel`, NOT
  `androidx.hilt.navigation.compose.hiltViewModel`.
- Firebase dependencies are provided as nullable with `Noop*` fallbacks. Noops are for debug
  and tests only; release builds must fail closed (see security rules).

## Authentication and data

- Firebase Auth (email/password + Google Sign-In) is for identity only.
- All application data and media go through the Spring Boot REST API (`/api/v1/`).
  Firestore, Realtime Database, and Supabase are not used for app data.
- Uploads: multipart POST to `/api/v1/media/upload` (and `/api/v1/media/upload/voice` for
  voice notes).
- The backend verifies the Firebase ID token and enforces the `@must.ac.ke` /
  `@students.must.ac.ke` domains, `email_verified`, roles, and ownership on every request.
  Client-side checks are UX only.
- On `401`, refresh the token once (`getIdToken(true)`) and retry once, then sign out.
  Never loop.
- On logout, clear Room, DataStore, and caches, and unregister the FCM token.
- uid, name, and role in DataStore are UI hints only; they never grant access.

## Simplicity (DRY vs KISS: KISS wins ties)

- Extract on the third repetition, not the second. Duplication is cheaper than the wrong
  abstraction.
- No interface with a single implementation unless it is a repository boundary or needed
  for a test fake.
- No new abstraction, dependency, or module for hypothetical future needs.
- Smallest change that solves the task. No unrelated refactors or reformatting.

## Code quality

- ktlint enforces style (`ignoreFailures = false`, so violations fail the build); detekt
  (`detekt.yml`) enforces structure (LongMethod 60 lines, LargeClass 600 lines) with
  `ignoreFailures = true`. Read the output of both and leave no new violations in files you
  touch.
- Do not edit `detekt.yml` or suppress rules to make warnings disappear without asking.
- Timber for all logging, never `Log.*`. No logging in release builds.
- All user-facing strings in `strings.xml`.
- Named constants for magic strings and numbers (`companion object` or top-level `object`).
  Layout dp values come from theme/spacing tokens and are exempt.
- Prefer self-documenting code. Comment only the *why* of non-obvious business rules, using
  a short one-line KDoc.

## Workflow

- Plan first for changes touching more than 2-3 files; wait for approval on architectural
  changes.
- Ask before adding or upgrading a dependency, including bumping to "latest" or an alpha.
  Versions live in `libs.versions.toml`.
- Every behavior change ships with tests (see `.claude/rules/testing.md`).
- Run `./gradlew ktlintCheck detekt test` before declaring a task done.
- When making an architectural or technical decision, state the reasoning and trade-off in
  one or two sentences.
- Flag every security-relevant location you touch or notice, even if it is out of scope for
  the task (see `.claude/rules/security.md`).

## Git

- Branches: `main` → `dev` → `feature/<name>`. All PRs target `dev`, never `main`.
- Conventional Commits: `feat(auth):`, `fix(chat):`, `refactor(core):`, `test(discovery):`,
  `docs:`, `chore:`.
- PR titles: `[FEATURE] Add AI search screen` / `[FIX] Chat scroll position bug`.