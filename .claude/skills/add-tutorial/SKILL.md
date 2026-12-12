---
name: add-tutorial
description: Add an interactive spotlight tutorial for a feature screen (TutorialFlow entry, target keys, isolated sandbox ViewModel and Screen, unit and Compose tests, and navigation wiring) following docs/tutorial-guide.md. Use when asked to add a tutorial or onboarding flow, e.g. "/add-tutorial home HomeOnboarding".
---

# Add an interactive tutorial

Arguments: `<feature> <TutorialName>` (e.g. `home HomeOnboarding` or `player PlayerSandbox`). Read `docs/tutorial-guide.md` first for the full reference.

## Steps

1. **Define the flow (owning feature or `:app`):**
   - Declare a `TutorialFlow(key = "<snake_case_key>", version = 1)` constant in the owning feature (`:feature:<feature>:ui/tutorial/<Feature>TutorialFlows.kt` if auto-launched, or directly inside `<Flow>TutorialGraph.kt` in `:app` otherwise). Never edit `TutorialFlow.kt` in `:feature:tutorial:domain` when adding a new flow.
   - Ensure `:feature:<feature>:ui/build.gradle.kts` depends on `project(":core:ui")`. Add `project(":feature:tutorial:domain")` **only** if that feature's production screen auto-launches via `ObserveTutorialCompletedUseCase` — never add `:feature:tutorial:domain` to a secondary segment module that only displays tutorial steps.
2. **Prepare the stateless content composable (`:feature:<feature>:ui`):**
   - If the target screen is not yet split, extract a stateless `<Screen>Content(uiState, onIntent)` from `<Screen>Screen(viewModel)`.
   - Define `internal enum class <Screen>TutorialTarget : TutorialTargetKey` (one key per UI element, reusable across flows).
   - Attach `Modifier.tutorialTarget(<Screen>TutorialTarget.XXX)` **after** outer `.padding(...)` inside `<Screen>Content`. Outside a tutorial, the modifier is a no-op; during a tutorial, it reports `boundsInWindow()` and attaches a `BringIntoViewRequester` for automatic scroll-to-target.
3. **Create the isolated dumb segment ViewModel (`:feature:<feature>:ui`):**
   - Never add `if (isTutorial)` flags to the production ViewModel, and never inject `CompleteTutorialUseCase` or reference `TutorialFlow` inside a segment ViewModel.
   - Create `<TutorialName>ViewModel.kt` (naming secondary feature segments by their own capability, e.g. `opensettings/HomeOpenSettingsTutorialViewModel.kt`) with:
     - a step enum implementing `TutorialSegmentStep` (`enum class <TutorialName>Step(override val targetKey: TutorialTargetKey) : TutorialSegmentStep`) and `val <SEGMENT>_STEP_COUNT: Int = <TutorialName>Step.entries.size`,
     - an `internal fun sampleStateForStep(step: <TutorialName>Step): <Screen>UiState` mapping every step to its deterministic sample state,
     - `TutorialSegmentStepMachine(steps = <TutorialName>Step.entries, canGoBackToPreviousSegment = canGoBackToPreviousSegment, stateForStep = ::sampleStateForStep)` from `:core:domain` to drive `initialState(startAtLastStep)`, `advance`, `previous`, `skip`, and `updateSampleState` so forward steps, `PreviousClicked`, and `startAtLastStep = true` never drift out of sync,
     - `data class <TutorialName>UiState(val sampleState: ..., val currentStep: ... = ..., val canGoBackToPreviousSegment: Boolean = false, val exit: TutorialSegmentExit? = null)` with computed `currentStepIndex` and `canGoBack`,
     - `sealed interface <TutorialName>Intent` (`NextClicked`, `PreviousClicked`, `SkipClicked`, screen action wrappers),
     - `@HiltViewModel(assistedFactory = <TutorialName>ViewModel.Factory::class)` with `@AssistedInject constructor(@Assisted("startAtLastStep") startAtLastStep: Boolean, @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean)` (omit Kotlin default values on `@AssistedInject` parameters so Hilt KSP does not fail).
   - Emit `TutorialSegmentExit.COMPLETED`, `TutorialSegmentExit.SKIPPED`, or `TutorialSegmentExit.PREVIOUS` (on step 0 when `canGoBackToPreviousSegment == true`).
   - Keep `SpotlightShape`, `Dp`, and user-visible tooltip strings out of the ViewModel.
4. **Create the sandbox Screen (`:feature:<feature>:ui`):**
   - Create `<TutorialName>Screen.kt` with the uniform segment signature (`onSegmentCompleted`, `onSkipped`, `modifier`, `progress: TutorialProgress? = null`, `isFinalSegment: Boolean = ...`, `canGoBackToPreviousSegment: Boolean = false`, `startAtLastStep: Boolean = false`, `onPreviousSegment: () -> Unit = {}`, `onStepChanged: (Int) -> Unit = {}`, `settleDelayMs: Long = DEFAULT_TUTORIAL_SETTLE_DELAY_MS`, `animateInitialReveal: Boolean = true`, `viewModel = hiltViewModel<..., ...Factory>(creationCallback = ...)`).
   - In `<TutorialName>Screen`, forward `exit = uiState.exit`, `currentStepIndex = uiState.currentStepIndex`, and the segment callbacks (`onSegmentCompleted`, `onSkipped`, `onPreviousSegment`, `onStepChanged`) into `internal fun <TutorialName>Content(...)` (do **not** invoke `TutorialSegmentEffects` separately outside `TutorialSegmentScaffold`).
   - In `<TutorialName>Content`, wrap `<Screen>Content(...)` in `TutorialSegmentScaffold` (`:core:ui`) passing `currentStep`, `tooltipContent`, `onNextClick`, `onDismissClick`, `canGoBack = uiState.canGoBack`, `onPreviousClick`, `settleDelayMs = settleDelayMs`, `animateInitialReveal = animateInitialReveal`, `exit = uiState.exit`, `currentStepIndex = uiState.currentStepIndex`, `onSegmentCompleted`, `onSkipped`, `onPreviousSegment`, and `onStepChanged` so `TutorialSegmentScaffold` gates exit dispatch until `TutorialOverlay`'s reverse iris-out (`260ms`) finishes (and configure `backBehavior = TutorialBackBehavior.STEP_BACK_OR_DISMISS` / `ALWAYS_DISMISS` or `onRequestScrollToTarget` if the screen uses custom scroll containers such as `LazyColumn`).
   - Map each step to `TutorialTooltipContent` in a private `toTooltipContent(isFinalSegment, progress, previousLabel)` function inside the Composable file: pass `previousLabel = if (uiState.canGoBack) stringResource(CoreUiR.string.tutorial_action_previous) else null` (use `"Previous"`, **not** `"Back"`), pass `progress = progress`, set `isFinalStep = isFinalSegment` on the segment's final step so `:core:ui` resolves default `"Next"` / `"Done"` / `"Close"` strings from `strings.xml`, and use `SpotlightShape.Circle` for circular controls.
5. **Wire nested tutorial graph & coordinator (`:app`):**
   - Add a nested `<Flow>TutorialGraph : Destination.Graph` under `<Feature>Graph` in `app/.../ui/navigation/Destination.kt` (one `@Serializable data object` implementing `Destination.Screen` per segment route) and register every new `Destination.Screen` in `RegisteredAnalyticsScreens` and `Destination.Screen.toAnalyticsScreenName()` in `app/.../ui/navigation/NavigationAnalytics.kt`.
   - Create `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` using `internal fun NavGraphBuilder.<flow>TutorialGraph(navController: NavHostController)` and the `tutorialFlowGraph(navController = navController, flow = <Feature>TutorialFlows.Xxx, graphRoute = Destination.<Feature>Graph.<Flow>TutorialGraph)` DSL (`app/.../ui/tutorial/TutorialFlowGraphDsl.kt`).
   - Register each segment in order with `segment(route = ..., stepCount = ..., isEnabled = ...) { bindings -> ... }` (no manual `TutorialFlowGraphConfig` or `segmentIndex`), forwarding `bindings` (`onSegmentCompleted`, `onSkipped`, `progress`, `isFinalSegment`, `canGoBackToPreviousSegment`, `startAtLastStep`, `onPreviousSegment`, `onStepChanged`, `settleDelayMs = bindings.settleDelayMs`, and `animateInitialReveal = bindings.animateInitialReveal`). When sharing sandbox state across segments or dynamically toggling conditional segments, read `bindings.session` and write via `bindings.onUpdateSession` with typed `TutorialSessionKey<T>` (`:core:domain`).
   - Call `<flow>TutorialGraph(navController)` from the parent feature graph in `app/.../ui/navigation/graphs/<Feature>Graph.kt` (not `App.kt`).
   - If auto-launching for first-time users, observe `ObserveTutorialCompletedUseCase(<Feature>TutorialFlows.Xxx)` at the entry screen and navigate to `Destination.<Feature>Graph.<Flow>TutorialGraph`.
6. **Tests:**
   - Unit test `<TutorialName>ViewModelTest.kt` under `feature/<feature>/ui/src/test` with `MainDispatcherRule` (no `FakeTutorialRepository` needed for dumb segments): forward step progression, `PreviousClicked` local stepping with deterministic `sampleStateForStep` rollback and `TutorialSegmentExit.PREVIOUS`, `startAtLastStep` step and sample state synchronization, target interaction, skip, and completion exit outcomes.
   - Verify `NavigationAnalyticsTest` covers every new `Destination.Screen` route.
   - Compose test `<TutorialName>ScreenTest.kt` under `feature/<feature>/ui/src/androidTest` with `androidx.compose.ui.test.junit4.v2.createComposeRule` and a hand-built `<TutorialName>ViewModel`: progress text, `"Previous"` button visibility and action, `"Done"`/`"Next"` label, and segment callbacks (`onSegmentCompleted`, `onSkipped`, `onPreviousSegment`, `onStepChanged`).
7. **Verify:**
   - Run `./gradlew :core:domain:testDebugUnitTest :core:ui:testDebugUnitTest :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :feature:tutorial:domain:testDebugUnitTest :feature:<feature>:ui:testDebugUnitTest :feature:<feature>:ui:compileDebugAndroidTestKotlin :app:assembleDebug`.
8. Finish with the file list and the exact `git add` / `git commit` commands (`feat(<feature>): add <TutorialName> tutorial`).
