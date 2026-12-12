---
name: add-tutorial
description: Add an interactive spotlight tutorial for a feature screen (TutorialFlow entry, target keys, isolated sandbox ViewModel and Screen, unit and Compose tests, and navigation wiring) following docs/tutorial-guide.md. Use when asked to add a tutorial or onboarding flow, e.g. "/add-tutorial home HomeOnboarding".
---

# Add an interactive tutorial

Arguments: `<feature> <TutorialName>` (e.g. `home HomeOnboarding` or `player PlayerSandbox`). Read `docs/tutorial-guide.md` first for the full reference.

## Steps

1. **Register the flow (`:feature:tutorial:domain`):**
   - Add an enum entry to `feature/tutorial/domain/src/main/java/com/example/upk/tutorial/domain/models/TutorialFlow.kt` with a snake_case `key` and `version = 1`.
   - Ensure `:feature:<feature>:ui/build.gradle.kts` depends on `project(":core:ui")`. Add `project(":feature:tutorial:domain")` **only** if that feature's production screen auto-launches via `ObserveTutorialCompletedUseCase` — never add `:feature:tutorial:domain` to a secondary segment module that only displays tutorial steps.
2. **Prepare the stateless content composable (`:feature:<feature>:ui`):**
   - If the target screen is not yet split, extract a stateless `<Screen>Content(uiState, onIntent)` from `<Screen>Screen(viewModel)`.
   - Define `internal enum class <Screen>TutorialTarget : TutorialTargetKey` (one key per UI element, reusable across flows).
   - Attach `Modifier.tutorialTarget(<Screen>TutorialTarget.XXX)` **after** outer `.padding(...)` inside `<Screen>Content`. Outside a tutorial, the modifier is a no-op.
3. **Create the isolated dumb segment ViewModel (`:feature:<feature>:ui`):**
   - Never add `if (isTutorial)` flags to the production ViewModel, and never inject `CompleteTutorialUseCase` or reference `TutorialFlow` inside a segment ViewModel.
   - Create `<TutorialName>ViewModel.kt` (naming secondary feature segments by their own capability, e.g. `opensettings/HomeOpenSettingsTutorialViewModel.kt`) with:
     - a step enum implementing `TutorialSegmentStep` (`enum class <TutorialName>Step(override val targetKey: TutorialTargetKey) : TutorialSegmentStep`) and `val <SEGMENT>_STEP_COUNT: Int = <TutorialName>Step.entries.size`,
     - `data class <TutorialName>UiState(val currentStep: ..., val sampleState: ..., val canGoBackToPreviousSegment: Boolean = false, val exit: TutorialSegmentExit? = null)` with computed `currentStepIndex` and `canGoBack`,
     - `sealed interface <TutorialName>Intent` (`NextClicked`, `PreviousClicked`, `SkipClicked`, screen action wrappers),
     - `@HiltViewModel(assistedFactory = <TutorialName>ViewModel.Factory::class)` with `@AssistedInject constructor(@Assisted("startAtLastStep") startAtLastStep: Boolean, @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean)` (omit Kotlin default values on `@AssistedInject` parameters so Hilt KSP does not fail).
   - Emit `TutorialSegmentExit.COMPLETED`, `TutorialSegmentExit.SKIPPED`, or `TutorialSegmentExit.PREVIOUS` (on step 0 when `canGoBackToPreviousSegment == true`).
   - Keep `SpotlightShape`, `Dp`, and user-visible tooltip strings out of the ViewModel.
4. **Create the sandbox Screen (`:feature:<feature>:ui`):**
   - Create `<TutorialName>Screen.kt` with the uniform segment signature (`onSegmentCompleted`, `onSkipped`, `modifier`, `progress: TutorialProgress? = null`, `isFinalSegment: Boolean = ...`, `canGoBackToPreviousSegment: Boolean = false`, `startAtLastStep: Boolean = false`, `onPreviousSegment: () -> Unit = {}`, `onStepChanged: (Int) -> Unit = {}`, `viewModel = hiltViewModel<..., ...Factory>(creationCallback = ...)`), delegating UI rendering to `internal fun <TutorialName>Content(...)`.
   - Dispatch `uiState.exit` (`COMPLETED`, `SKIPPED`, `PREVIOUS`) and `uiState.currentStepIndex` via `LaunchedEffect`.
   - Provide `LocalTutorialOverlayState` via `rememberTutorialOverlayState()` wrapping a `Box` with `<Screen>Content(...)` and `TutorialOverlay(..., onPreviousClick = if (uiState.canGoBack) { { onIntent(...PreviousClicked) } } else null)`.
   - Map each step to `TutorialTooltipContent` in a private `toTooltipContent(isFinalSegment, progress, canGoBack)` function inside the Composable file: use `"Previous"` (not `"Back"`) when `canGoBack`, pass `progress = progress`, set `"Done"` vs `"Next"` based on `isFinalSegment`, use `stringResource` where localized, and use `SpotlightShape.Circle` for circular controls.
5. **Wire nested tutorial graph & coordinator (`:app`):**
   - Add a nested `<Flow>TutorialGraph` under `<Feature>Graph` in `app/.../ui/navigation/Destination.kt` (one `@Serializable data object` per segment route) and map each segment route in `app/.../ui/navigation/NavigationAnalytics.kt`.
   - Create `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` defining a `TutorialFlowGraphConfig` (in `app/.../ui/tutorial/TutorialSegmentHost.kt`) and `internal fun NavGraphBuilder.<flow>TutorialGraph(navController: NavHostController)` with `navigation<Destination.<Feature>Graph.<Flow>TutorialGraph>` and fade-only route transitions (`fadeIn(animationSpec = tween(150))`, `fadeOut(animationSpec = tween(150))`).
   - Wrap each segment `composable` with `TutorialSegmentHost(navController, backStackEntry, config, segmentIndex) { bindings -> ... }`, forwarding `bindings` (`progress`, `isFinalSegment`, `canGoBackToPreviousSegment`, `startAtLastStep`, `onSegmentCompleted`, `onSkipped`, `onPreviousSegment`, `onStepChanged`) into the segment screen. `TutorialSegmentHost` scopes `TutorialFlowCoordinatorViewModel` to the tutorial graph back stack entry, handles segment navigation via `resolveTutorialSegmentNavigation` (`popUpTo` inclusive + `launchSingleTop`), and calls `popBackStack` (`inclusive = true`) only once `isFlowExited == true`.
   - Call `<flow>TutorialGraph(navController)` from the parent feature graph in `app/.../ui/navigation/graphs/<Feature>Graph.kt` (not `App.kt`).
   - If auto-launching for first-time users, observe `ObserveTutorialCompletedUseCase(TutorialFlow.XXX)` at the entry screen and navigate to `Destination.<Feature>Graph.<Flow>TutorialGraph`.
6. **Tests:**
   - Unit test `<TutorialName>ViewModelTest.kt` under `feature/<feature>/ui/src/test` with `MainDispatcherRule` (no `FakeTutorialRepository` needed for dumb segments): forward step progression, `PreviousClicked` local stepping and `TutorialSegmentExit.PREVIOUS`, `startAtLastStep`, target interaction, skip, and completion exit outcomes.
   - Compose test `<TutorialName>ScreenTest.kt` under `feature/<feature>/ui/src/androidTest` with `androidx.compose.ui.test.junit4.v2.createComposeRule` and a hand-built `<TutorialName>ViewModel`: progress text, `"Previous"` button visibility and action, `"Done"`/`"Next"` label, and segment callbacks (`onSegmentCompleted`, `onSkipped`, `onPreviousSegment`, `onStepChanged`).
7. **Verify:**
   - Run `./gradlew :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :feature:tutorial:domain:testDebugUnitTest :feature:<feature>:ui:testDebugUnitTest :feature:<feature>:ui:compileDebugAndroidTestKotlin :app:assembleDebug`.
8. Finish with the file list and the exact `git add` / `git commit` commands (`feat(<feature>): add <TutorialName> tutorial`).
