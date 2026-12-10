---
paths:
  - "**/src/test/**/*.kt"
  - "**/src/androidTest/**/*.kt"
---

# Testing rules

- Prefer hand-written fakes over mocks. Mock only at boundaries you cannot fake.
- Use the JUnit version already configured in Gradle; do not mix JUnit 4 and 5 without asking.
- ViewModel tests: `runTest` + `Dispatchers.setMain` with `StandardTestDispatcher` or
  `UnconfinedTestDispatcher`, and injected dispatchers. Never use the deprecated
  `TestCoroutineDispatcher`.
  Test Flows with `first()` / `toList()` (or Turbine if added to Gradle) and assert the full
  state sequence (e.g., Loading → Success/Error).
- Test behavior, not implementation. Do not assert on private methods or call counts unless
  the call is the behavior.
- One behavior per test, named by behavior (e.g. `invalidEmail_showsDomainError`).
- Cover the failure path of every repository and use case, including cancellation and
  network errors, not only the happy path.
- Instrumented tests need the emulator and the backend on `localhost:8080`. Do not make
  unit tests depend on either.
- Compose UI tests: find nodes by semantics (`testTag`, text, content description), not by
  position. Add `testTag` only to nodes a test actually uses, not to every element.
- Never weaken or delete a failing test to make the build pass. Fix the code, or explain why
  the test is wrong.