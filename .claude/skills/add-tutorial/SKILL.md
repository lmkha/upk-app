---
name: add-tutorial
description: Add an interactive spotlight tutorial for a feature screen (TutorialFlow entry, target keys, isolated sandbox ViewModel + Screen + Entry, unit and Compose tests, and navigation wiring) following docs/tutorial-guide.md. Use when asked to add a tutorial or onboarding flow, e.g. "/add-tutorial home HomeOnboarding".
---

# Add an interactive tutorial

Arguments: `<feature> <TutorialName>` (e.g. `home HomeOnboarding` or `player PlayerSandbox`). Read `docs/tutorial-guide.md` first for the full reference.

## Steps

1. **Define the flow (owning feature or `:app`):**
   - Declare a `TutorialFlow(key = "<snake_case_key>", version = 1)` constant in the owning feature (`:feature:<feature>:ui/tutorial/<Feature>TutorialFlows.kt` if auto-launched, or directly inside `<Flow>TutorialGraph.kt` in `:app` otherwise). Never edit `TutorialFlow.kt` in `:feature:tutorial:domain` when adding a new flow.
   - Ensure `:feature:<feature>:ui/build.gradle.kts` depends on `project(":core:ui")` (which re-exports `:core:domain` and `TutorialFlowController`). Add `project(":feature:tutorial:domain")` **only** if that feature's production screen auto-launches via `ObserveTutorialCompletedUseCase` — never add `:feature:tutorial:domain` to a secondary segment module that only displays tutorial steps.
2. **Prepare the stateless content composable (`:feature:<feature>:ui`):**
   - If the target screen is not yet split, extract a stateless `<Screen>Content(uiState, onIntent)` from `<Screen>Screen(viewModel)`.
   - Define `internal enum class <Screen>TutorialTarget : TutorialTargetKey` (one key per UI element, reusable across flows).
   - Attach `Modifier.tutorialTarget(<Screen>TutorialTarget.XXX)` **after** outer `.padding(...)` inside `<Screen>Content`. Outside a tutorial, the modifier is a no-op; during a tutorial, it reports `boundsInWindow()` and attaches a `BringIntoViewRequester` for automatic scroll-to-target.
3. **Create the segment ViewModel (`:feature:<feature>:ui`):**
   - Always give every tutorial segment its own ViewModel regardless of sandbox state complexity (never add `if (isTutorial)` flags to production ViewModels, never use `@AssistedFactory` or duplicate session/cursor state machines, and never inject `CompleteTutorialUseCase` or reference `TutorialFlow`).
   - Create `<TutorialName>ViewModel.kt` (naming secondary feature segments by their own capability, e.g. `opensettings/HomeOpenSettingsTutorialViewModel.kt`) with:
     - `enum class <TutorialName>Step(override val targetKey: TutorialTargetKey) : TutorialSegmentStep`,
     - `internal fun sampleStateForStep(step: <TutorialName>Step): <Screen>UiState` when the sandbox UI varies per step,
     - `data class <TutorialName>UiState(...)` holding `activeStep: <TutorialName>Step? = null`, `progress: TutorialProgress? = null`, `canGoBack: Boolean = false`, `isFinalStep: Boolean = false`, and sandbox state (`sampleState`) when needed,
     - `sealed interface <TutorialName>Intent` (`NextClicked`, `PreviousClicked`, `SkipClicked`, `ExitAnimationFinished`, screen action intents),
     - `@HiltViewModel class <TutorialName>ViewModel @Inject constructor(private val flowController: TutorialFlowController) : ViewModel()`.
   - Observe `flowController.observeSegment(<TutorialName>Segment.id)` directly in `init`, mapping `TutorialSegmentSnapshot` into `<TutorialName>UiState`. Preserve `sampleState` when `activeStepIndex == null` (during exit animation) or when `nextStep == state.activeStep` (so config changes preserve off-step previews), and call `flowController.next(...)` / `previous(...)` / `skip(...)` / `onExitAnimationFinished(...)` directly inside `onIntent`.
   - Keep `SpotlightShape`, `Dp`, and user-visible tooltip strings out of the ViewModel.
4. **Create `<TutorialName>Segment` & `<TutorialName>Screen` (`:feature:<feature>:ui`):**
   - Define `object <TutorialName>Segment : TutorialSegmentEntry` with `override val id: TutorialSegmentId = TutorialSegmentId("<unique_segment_id>")`, `override val stepCount: Int = <TutorialName>Step.entries.size`, and `Content(modifier)` delegating to `<TutorialName>Screen(modifier = modifier)` (no separate `*_STEP_COUNT` constants).
   - Split the Composable into stateful `@Composable fun <TutorialName>Screen(modifier: Modifier = Modifier, viewModel: <TutorialName>ViewModel = hiltViewModel())` (collecting `uiState` via `collectAsStateWithLifecycle()` with zero `LaunchedEffect` bridges or controller props) and stateless `@Composable internal fun <TutorialName>Content(uiState, onIntent, modifier)`.
   - Inside `<TutorialName>Content`, wrap `<Screen>Content(...)` in `TutorialSegmentScaffold(currentStep = uiState.activeStep, tooltipContent = ..., onNextClick = { onIntent(NextClicked) }, onDismissClick = { onIntent(SkipClicked) }, canGoBack = uiState.canGoBack, onPreviousClick = { onIntent(PreviousClicked) }, onExitAnimationFinished = { onIntent(ExitAnimationFinished) }, modifier = modifier)` (`:core:ui`). Configure `backBehavior` or `onRequestScrollToTarget` if needed.
   - Map each step to `TutorialTooltipContent` in a private `toTooltipContent(isFinalStep, progress, previousLabel)` function: pass `previousLabel = if (uiState.canGoBack) stringResource(CoreUiR.string.tutorial_action_previous) else null` (use `"Previous"`, **not** `"Back"`), `progress = uiState.progress`, and `isFinalStep = uiState.isFinalStep` on the final step so `:core:ui` resolves default `"Next"` / `"Done"` / `"Close"` strings from `strings.xml`. Set `SpotlightShape.Circle` for circular controls and optional `tapHintOverride` / `tooltipPlacementOverride` as needed.
5. **Wire nested tutorial graph in `:app`:**
   - Add a nested `<Flow>TutorialGraph : Destination.Graph` under `<Feature>Graph` in `app/.../ui/navigation/Destination.kt` (one `@Serializable data object` implementing `Destination.Screen` per segment route) and register every new `Destination.Screen` in `RegisteredAnalyticsScreens` and `Destination.Screen.toAnalyticsScreenName()` in `app/.../ui/navigation/NavigationAnalytics.kt`.
   - Create `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` using `internal fun NavGraphBuilder.<flow>TutorialGraph(navController: NavHostController)` and the `tutorialFlowGraph(navController = navController, flow = <Feature>TutorialFlows.Xxx, graphRoute = Destination.<Feature>Graph.<Flow>TutorialGraph)` DSL (`app/.../ui/tutorial/TutorialFlowGraphDsl.kt`).
   - Register each segment in order with `segment(route = ..., entry = <TutorialName>Segment, isEnabled = ..., overlayConfig = ...)`. `TutorialSegmentHost` anchors `TutorialFlowHostViewModel` (starting and clearing the `@Singleton` `TutorialFlowSessionManager`) and provides `LocalTutorialOverlayConfig` automatically. When sharing sandbox state across segments or dynamically toggling conditional segments, observe `snapshot.session` and write via `flowController.updateSession` / `flowController.clearSession` with typed `TutorialSessionKey<T>` (`:core:domain`).
   - Call `<flow>TutorialGraph(navController)` from the parent feature graph in `app/.../ui/navigation/graphs/<Feature>Graph.kt` (not `App.kt`).
   - If auto-launching for first-time users, observe `ObserveTutorialCompletedUseCase(<Feature>TutorialFlows.Xxx)` at the entry screen and navigate to `Destination.<Feature>Graph.<Flow>TutorialGraph`.
6. **Tests:**
   - Unit test `<TutorialName>ViewModelTest.kt` under `feature/<feature>/ui/src/test` with `MainDispatcherRule` and `FakeTutorialFlowController`: `<TutorialName>Segment.id`/`stepCount`, snapshot observation updates and `null` exit preservation, action intents calling `flowController.next(...)` or previewing sandbox state, and `NextClicked`/`PreviousClicked`/`SkipClicked`/`ExitAnimationFinished` forwarding.
   - Verify `NavigationAnalyticsTest` covers every new `Destination.Screen` route.
   - Compose test `<TutorialName>ScreenTest.kt` under `feature/<feature>/ui/src/androidTest` with `androidx.compose.ui.test.junit4.v2.createComposeRule`, a hand-written fake `TutorialFlowController`, and a hand-built `<TutorialName>ViewModel(controller)`: progress text, `"Previous"` button visibility and action, `"Done"`/`"Next"` label, sandbox state behavior, and exit completion.
7. **Verify:**
   - Run `./gradlew :core:domain:testDebugUnitTest :core:ui:testDebugUnitTest :feature:tutorial:domain:testDebugUnitTest :feature:tutorial:data:testDebugUnitTest :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :feature:<feature>:ui:testDebugUnitTest :feature:<feature>:ui:compileDebugAndroidTestKotlin :app:assembleDebug`.
8. Finish with the file list and the exact `git add` / `git commit` commands (`feat(<feature>): add <TutorialName> tutorial`).
