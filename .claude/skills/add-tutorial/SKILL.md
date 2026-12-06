---
name: add-tutorial
description: Add an interactive spotlight tutorial for a feature screen (TutorialFlow entry, target keys, isolated sandbox ViewModel and Screen, unit and Compose tests, and navigation wiring) following docs/tutorial-guide.md. Use when asked to add a tutorial or onboarding flow, e.g. "/add-tutorial home HomeOnboarding".
---

# Add an interactive tutorial

Arguments: `<feature> <TutorialName>` (e.g. `home HomeOnboarding` or `player PlayerSandbox`). Read `docs/tutorial-guide.md` first for the full reference.

## Steps

1. **Register the flow (`:feature:tutorial:domain`):**
   - Add an enum entry to `feature/tutorial/domain/src/main/java/com/example/upk/tutorial/domain/models/TutorialFlow.kt` with a snake_case `key` and `version = 1`.
   - Ensure `:feature:<feature>:ui/build.gradle.kts` depends on `project(":core:ui")` and `project(":feature:tutorial:domain")`.
2. **Prepare the stateless content composable (`:feature:<feature>:ui`):**
   - If the target screen is not yet split, extract a stateless `<Screen>Content(uiState, onIntent)` from `<Screen>Screen(viewModel)`.
   - Define `enum class <Screen>TutorialTarget : TutorialTargetKey` (one key per UI element, reusable across flows).
   - Attach `Modifier.tutorialTarget(<Screen>TutorialTarget.XXX)` **after** outer `.padding(...)` inside `<Screen>Content`. Outside a tutorial, the modifier is a no-op.
3. **Create the isolated sandbox ViewModel (`:feature:<feature>:ui`):**
   - Never add `if (isTutorial)` flags to the production ViewModel.
   - Create `<TutorialName>ViewModel.kt` with:
     - a step enum implementing `TutorialStep` (`enum class <TutorialName>Step(override val targetKey: TutorialTargetKey) : TutorialStep` with `override val flow: TutorialFlow = TutorialFlow.XXX`),
     - `data class <TutorialName>UiState(val currentStep: ..., val sampleState: ..., val isFinished: Boolean = false)`,
     - `sealed interface <TutorialName>Intent` (`NextClicked`, `SkipClicked`, screen action wrapper),
     - `@HiltViewModel` injecting `CompleteTutorialUseCase` (and calling it on finish or skip; rethrow `CancellationException`).
   - Keep `SpotlightShape`, `Dp`, and user-visible tooltip strings out of the ViewModel.
4. **Create the sandbox Screen (`:feature:<feature>:ui`):**
   - Create `<TutorialName>Screen.kt` taking `onFinished: () -> Unit`, `modifier: Modifier = Modifier`, and `viewModel: <TutorialName>ViewModel = hiltViewModel()`.
   - Provide `LocalTutorialOverlayState` via `rememberTutorialOverlayState()` wrapping a `Box` with `<Screen>Content(...)` and `TutorialOverlay(...)`.
   - Map each step to `TutorialTooltipContent` in a private `toTooltipContent()` function inside the Composable file (using `stringResource` where localized and `SpotlightShape.Circle` for circular controls).
5. **Wire navigation (`:app`):**
   - Group the feature's routes inside a nested `<Feature>Graph` in `app/.../ui/navigation/Destination.kt` (one `@Serializable data object` per tutorial) and add the analytics screen name in `app/.../ui/navigation/NavigationAnalytics.kt`.
   - Add `composable<Destination.<Feature>Graph.<TutorialName>>` in `app/.../ui/app/App.kt`, popping the tutorial route inclusively on finish/skip.
   - If the flow spans multiple feature modules, keep a single `TutorialFlow`, put each secondary feature's segment in its own `tutorial/<flow>/` subpackage (reusing that screen's shared `XxxTutorialTarget`), and chain all routes inside the owning `<Feature>Graph` in `App.kt` (`popUpTo<PrevTutorial> { inclusive = true }`): earlier screens invoke `onContinueToX` without calling `CompleteTutorialUseCase`; only the final screen (or Skip on any screen) calls `CompleteTutorialUseCase`.
   - If auto-launching for first-time users, observe `ObserveTutorialCompletedUseCase(TutorialFlow.XXX)` at the entry point.
6. **Tests:**
   - Unit test `<TutorialName>ViewModelTest.kt` under `feature/<feature>/ui/src/test` with `MainDispatcherRule` and a `FakeTutorialRepository`: step progression, target interaction, skip, completion persistence, and error handling.
   - Compose test `<TutorialName>ScreenTest.kt` under `feature/<feature>/ui/src/androidTest` with `androidx.compose.ui.test.junit4.v2.createComposeRule` and a hand-built ViewModel.
7. **Verify:**
   - Run `./gradlew :feature:tutorial:domain:testDebugUnitTest :feature:<feature>:ui:testDebugUnitTest :feature:<feature>:ui:compileDebugAndroidTestKotlin :app:assembleDebug`.
8. Finish with the file list and the exact `git add` / `git commit` commands (`feat(<feature>): add <TutorialName> tutorial`).
