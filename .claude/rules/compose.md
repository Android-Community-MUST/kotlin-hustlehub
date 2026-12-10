---
paths:
  - "**/ui/**/*.kt"
  - "**/sharedComposables/**/*.kt"
  - "**/navigation/**/*.kt"
---

# Compose and UI rules

## What "reusable composable" means here

A composable in `sharedComposables/` (or a feature's shared UI) must be:

- Stateless: state is hoisted, and it takes values plus lambdas.
- Free of ViewModel access, Hilt, navigation, and repository calls.
- Parameterized with `modifier: Modifier = Modifier` as the first optional parameter.
- Styled only through `MaterialTheme` (`colorScheme`, `typography`, `shapes`). No hex colors.
- Provided with a `@Preview` (light and dark where it makes sense).

Before creating a new composable, check `sharedComposables/` (HustleButton, HustleCard, ...)
for one that already does the job. Extract a new shared composable on its third use, not the
second.

## State and effects

- Collect with `collectAsStateWithLifecycle()`.
- Only screen-level composables obtain the ViewModel. Pass state and lambdas down.
- No side effects in composition. Use `LaunchedEffect` / `DisposableEffect`, with correct keys.
- Use `remember` for expensive objects and `derivedStateOf` for derived state.
- Lazy lists need stable `key`s (and `contentType` for mixed lists).
- Prefer immutable state classes. Do not put unstable types (e.g. `MutableList`) in state.

## Size and structure

- Keep composables under ~100 lines. Split into private composables in the same file first,
  and move to `sharedComposables/` only when reused.
- No more than ~6 parameters. If more are needed, group them into a state or config class.
- Avoid boolean flag parameters that switch layouts. Use separate composables or slots
  (`content: @Composable () -> Unit`).

## UI quality

- Strings via `stringResource`. No hardcoded text.
- Support light and dark mode.
- Provide `contentDescription` for meaningful images and icons (null only for decorative ones).
- Touch targets at least 48dp.
- Material 3 Expressive APIs need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.
- Never show raw exception or server messages. Map errors to string resources.