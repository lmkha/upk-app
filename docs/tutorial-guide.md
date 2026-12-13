# Interactive Tutorial (Spotlight Overlay) Guide

Concise developer reference for building interactive, step-by-step spotlight tutorials in the UPK app using the **Single-Source-of-Truth Coordinator + `TutorialSegmentEntry`** architecture.

---

## 1. Architecture Overview

The tutorial system keeps all flow state (cursor position, transition phase, exit gating, conditional segments, shared session, persistence, and analytics) inside `:app`'s graph-scoped coordinator, while feature modules expose stateless/sandbox segment entries (`TutorialSegmentEntry`) built on `:core:ui`:

```mermaid
flowchart LR
    App[":app<br/>tutorialFlowGraph DSL +<br/>TutorialFlowCoordinatorViewModel"] --> FeatureUi[":feature:&lt;name&gt;:ui<br/>XxxTutorialSegment (TutorialSegmentEntry)"]
    App --> TutDomain[":feature:tutorial:domain<br/>TutorialFlow + UseCases"]
    App --> Analytics[":core:analytics<br/>TutorialCompleted / TutorialSkipped"]
    FeatureUi --> CoreUi[":core:ui<br/>TutorialSegmentEntry + Scaffold + Overlay"]
    CoreUi --> CoreDomain[":core:domain<br/>Contracts + Session Keys"]
    FeatureUi -. "only if auto-launching" .-> TutDomain
    TutData[":feature:tutorial:data<br/>Proto DataStore + Hilt @Binds"] --> TutDomain
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:app` | `com.example.upk.ui.navigation`, `com.example.upk.ui.navigation.graphs.tutorial`, `com.example.upk.ui.tutorial` | Shared navigation infrastructure (`Destination`, `NavigationAnalytics`, `UpkNavHost`), flow-specific `<Flow>TutorialGraph` builders, and shared tutorial runtime (`TutorialFlowGraphDsl`, `TutorialFlowCoordinatorViewModel`, `TutorialSegmentHost`) |
| `:core:domain` | `com.example.upk.core.domain.tutorial` | Pure-Kotlin contracts (`TutorialTargetKey`, `TutorialSegmentStep`) and typed shared session contracts (`TutorialSessionKey`, `TutorialSessionSnapshot`) exposed via `api` by `:core:ui` and `:feature:tutorial:domain` |
| `:core:ui` | `com.example.upk.core.ui.tutorial` | Reusable overlay UI kit: `TutorialSegmentEntry`, `TutorialSegmentController`, `TutorialSegmentScaffold`, `TutorialOverlay`, `TutorialOverlayConfig`, `TutorialMotionSpec`, `LocalTutorialOverlayConfig`, extensible effect strategies (`TutorialScrimEffect`, `TutorialTooltipTransition`, `TutorialTapHintEffect`), `TutorialTooltipPlacement`, `TutorialBackBehavior`, `TutorialOverlayTiming`, `BringIntoView`-backed target tracking, touch blocker, `TutorialProgress`, localized navigation `strings.xml`, and TalkBack accessibility semantics |
| `:core:analytics` | `com.example.upk.core.analytics` | `AppAnalyticsEvent.TutorialCompleted(flowKey)` (`"tutorial_completed"`) and `AppAnalyticsEvent.TutorialSkipped(flowKey, stepIndex)` (`"tutorial_skipped"`) |
| `:feature:tutorial:domain` | `com.example.upk.tutorial.domain` | `TutorialFlow`, `TutorialRepository`, and use cases (`ObserveTutorialCompletedUseCase`, `CompleteTutorialUseCase`, `ResetTutorialsUseCase`) |
| `:feature:tutorial:data` | `com.example.upk.tutorial.data` | Proto DataStore (`tutorial_preferences.pb`) storing `map<string, int32> completed_versions`, Hilt bindings |
| `:feature:<name>:ui` | `com.example.upk.<name>.ui.tutorial` | Isolated dumb segment (`XxxTutorialSegment : TutorialSegmentEntry` + `XxxTutorialScreen` + standard `@HiltViewModel` `XxxTutorialViewModel` reusing stateless `XxxContent`); depends on `:core:ui`, and on `:feature:tutorial:domain` only if the production screen auto-launches via `ObserveTutorialCompletedUseCase` |

### Core Pattern: Single-Source-of-Truth Coordinator + `TutorialSegmentEntry`

Do **not** mix `if (isTutorial)` flags into production ViewModels, and do **not** duplicate flow step indices or exit flags inside feature segments. Instead:

1. Split the feature screen into a stateful `XxxScreen(viewModel)` and a stateless `XxxContent(uiState, onIntent)`.
2. Attach `Modifier.tutorialTarget(...)` inside `XxxContent`. When rendered normally (outside a tutorial), the modifier is a no-op; inside a tutorial, it tracks window bounds and registers a `BringIntoViewRequester`.
3. Build an isolated **dumb segment** in the feature's `ui` module:
   - Always pair the segment with a standard `@HiltViewModel class XxxTutorialViewModel @Inject constructor() : ViewModel()` (`XxxTutorialUiState` + `XxxTutorialIntent` + `onIntent`) regardless of how simple the screen's sandbox state is — never use `@AssistedFactory` or duplicate coordinator step-index/exit state machines.
   - Declare a step enum implementing `TutorialSegmentStep` and expose a singleton `XxxTutorialSegment : TutorialSegmentEntry` whose `stepCount` matches `XxxTutorialStep.entries.size`.
   - Split `XxxTutorialScreen(controller, modifier, viewModel = hiltViewModel())` (collecting `uiState`, syncing `StepChanged` from `controller.activeStepIndex`, and calling `controller.next()` when `pendingAdvance` is true) and stateless `internal XxxTutorialContent(...)` wrapping stateless `XxxContent` in `TutorialSegmentScaffold(controller, steps, ...)`.
   - When `StepChanged(null)` fires during exit animation, preserve `lastActiveStep` and `sampleState` so the background UI never flashes during exit; guard `if (step == state.activeStep) return` so configuration changes preserve off-step sandbox previews.
   - **Never** inject `CompleteTutorialUseCase` or reference `TutorialFlow` inside a segment ViewModel.
4. Orchestrate the flow from `:app` using `tutorialFlowGraph` DSL and `TutorialFlowCoordinatorViewModel` scoped to the nested navigation graph (`<Flow>TutorialGraph`):
   - Acts as the **single source of truth** for `TutorialFlowPhase` (`Active(cursor)`, `Exiting(fromSegmentIndex, fromStepIndex, pending)`, `Persisting`, `Exited`), shared `TutorialSessionSnapshot`, conditional segment predicates (`isEnabled`), unified global `TutorialProgress`, `canGoBack`, `isFinalStep`, `isSegmentTransition`, `CompleteTutorialUseCase`, and tutorial analytics (`TutorialCompleted`, `TutorialSkipped`).
   - Enters `TutorialFlowPhase.Exiting` when advancing past a segment's last step, stepping back past step `0`, or skipping — setting `controller.activeStepIndex = null` so `TutorialOverlay` runs its reverse exit animation before `controller.onExitAnimationFinished()` commits navigation or `Persisting -> Exited`.
   - Awaits `CompleteTutorialUseCase(flow)` **before** transitioning to `TutorialFlowPhase.Exited`, so `popBackStack` never destroys the `NavBackStackEntry` and cancels `viewModelScope` mid-DataStore write.

---

## 2. How `:core:ui` Tutorial Kit Works

```text
TutorialSegmentHost (:app)                   // provides TutorialSegmentController + LocalTutorialOverlayConfig
 └── XxxTutorialSegment.Content(controller)
      └── XxxTutorialScreen(controller)
           └── TutorialSegmentScaffold(controller, steps, ...)   // maps activeStepIndex -> Step + BringIntoView + LocalTutorialOverlayState
                └── Box
                     ├── XxxContent(...)                         // registers bounds & BringIntoViewRequester via tutorialTarget(key)
                     └── TutorialOverlay(...)                    // reads LocalTutorialOverlayConfig + overlayState.boundsFor(activeKey)
                          ├── SpotlightScrim                     // darkens screen & draws TutorialScrimEffect (CornerIris, Fade, ExpandFromTarget, ...)
                          ├── TutorialTouchBlocker               // blocks touches outside the cutout (4-rect Layout)
                          ├── TutorialTapHintEffect              // renders step override or config tap hint (PulseRipple, None, ...)
                          └── TutorialTooltipCard                // M3 card positioned by computeTooltipTopPx + TutorialTooltipTransition
```

### Public API (`com.example.upk.core.domain.tutorial` & `com.example.upk.core.ui.tutorial`)

| File | Role |
| --- | --- |
| `TutorialTargetKey.kt` (`:core:domain`) | Marker interface implemented by each feature's target enum |
| `TutorialSegmentStep.kt` (`:core:domain`) | Contract for a step within a feature segment (`val targetKey: TutorialTargetKey`), decoupled from `TutorialFlow` |
| `TutorialSessionKey.kt` (`:core:domain`) | Typed reference-equality key (`TutorialSessionKey<T>`) and immutable `TutorialSessionSnapshot` for shared flow state |
| `TutorialSegmentEntry.kt` | Exports `TutorialSegmentController` (active step index, progress, `canGoBack`, `isFinalStep`, `session`, and navigation/exit/session callbacks) and `TutorialSegmentEntry` (`stepCount` + `Content`) |
| `TutorialProgress.kt` (`model/`) | One-based global step progress (`currentStep`, `totalSteps`) with invariant checks |
| `TutorialBackBehavior.kt` (`model/`) | Configures system Back presses on `TutorialOverlay`: `STEP_BACK_OR_DISMISS` (default) or `ALWAYS_DISMISS` |
| `TutorialOverlayConfig.kt` (`model/`) | Bundles visual and motion options (`TutorialOverlayConfig`, `TutorialMotionSpec` with `Default` & `Instant` presets) and exposes `LocalTutorialOverlayConfig` |
| `TutorialTooltipContent.kt` (`model/`) | UI model for a step (`title`, `description`, nullable `nextLabel`, nullable `closeContentDescription`, `touchMode`, `cutoutShape`, `previousLabel`, `progress`, `isFinalStep`, optional `tapHintOverride`, optional `tooltipPlacementOverride`) |
| `TutorialTooltipPlacement.kt` (`model/`) | Vertical tooltip placement mode (`Auto`, `Above`, `Below`) |
| `SpotlightShape.kt` (`model/`) | `SpotlightShape.RoundedRect(cornerRadius)` or `SpotlightShape.Circle` |
| `TutorialTouchMode.kt` (`model/`) | `PASS_THROUGH_TARGET` (user can tap the highlighted control) or `INTERCEPT_ALL` (tooltip-only step) |
| `TutorialScrimEffect.kt` (`effect/`) | Draw-phase `fun interface TutorialScrimEffect` with `CornerIris` (default), `Fade`, `ExpandFromTarget`, and `None` presets |
| `TutorialTooltipTransition.kt` (`effect/`) | Graphics-layer `fun interface TutorialTooltipTransition` with `FadeSlideUp` (default), `FadeOnly`, `ScalePop`, and `None` presets |
| `TutorialTapHintEffect.kt` (`effect/`) | Strategy `interface TutorialTapHintEffect` with `PulseRipple` (default) and `None` presets |
| `TutorialOverlayTiming.kt` (`effect/`) | Exports `DEFAULT_TUTORIAL_SETTLE_DELAY_MS` (`80L`), `SEGMENT_HANDOFF_SETTLE_DELAY_MS` (`80L`), `DEFAULT_TUTORIAL_REVEAL_DURATION_MS` (`360`), `DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS` (`260`), step transition constants, and `resolveTutorialSettleDelayMs(isSegmentTransition)` |
| `TutorialOverlayState.kt` (`state/`) | Holds registered target bounds and `BringIntoViewRequester` instances, `rememberTutorialOverlayState()`, `bringIntoView(targetKey)`, `LocalTutorialOverlayState` |
| `TutorialTargetModifier.kt` | `Modifier.tutorialTarget(targetKey, enabled)` — attaches `BringIntoViewRequester`, reports `boundsInWindow()`, and cleans up on dispose |
| `TutorialSegmentScaffold.kt` | Controller-driven and low-level `TutorialSegmentScaffold` overloads; reads `LocalTutorialOverlayConfig` by default, forwards `onExitAnimationFinished` directly from `TutorialOverlay`, and centralizes `LocalTutorialOverlayState`, automatic `bringIntoView`, and `Box` |
| `TutorialOverlay.kt` | Thin orchestrator delegating lifecycle/reveal animations to `rememberTutorialOverlayMotionState`, reading `TutorialOverlayConfig` (defaulting to `LocalTutorialOverlayConfig.current`), positioning the tooltip via `computeTooltipTopPx`, and rendering the 4 strategy-backed overlay layers |
| `res/values/strings.xml` | Shared strings (`tutorial_action_previous`, `tutorial_action_next`, `tutorial_action_done`, `tutorial_action_close`, `tutorial_progress_content_description`, `tutorial_overlay_pane_title`) |

### Internal Components (`internal` to `:core:ui`)

| File | Role |
| --- | --- |
| `state/TutorialOverlayMotionState.kt` | Owns `settledBounds`, `settledContent`, `isExiting`, `rememberSaveable` replay guard, reduced-motion resolution, and coordinated enter/exit `Animatable` progression |
| `component/SpotlightScrim.kt` | Thin `Canvas` (`CompositingStrategy.Offscreen`) delegating drawing to the active `TutorialScrimEffect` |
| `component/TutorialTouchBlocker.kt` | Custom 4-rect `Layout` (Top/Bottom/Left/Right) around `targetRect` so real touches pass through the hole |
| `component/TapHintIndicator.kt` | Pulsing ripple at the spotlight center used internally by `TutorialTapHintEffect.PulseRipple` |
| `component/TutorialTooltipPositioner.kt` | Pure vertical tooltip positioning math (`computeTooltipTopPx`) |
| `component/TutorialTooltipCard.kt` | Material 3 tooltip card resolving `:core:ui` resource defaults (`Next` vs `Done` via `isFinalStep`, `Close`), adding TalkBack semantics (`isTraversalGroup`, `LiveRegionMode.Polite`, `heading()`, `"Step X of Y"` `contentDescription`), and rendering progress and action buttons |

### Customizing Overlay Effects & Motion

Effect and timing choices are decoupled from feature screens through three layers of precedence:

1. **Flow-level default:** Pass `overlayConfig = TutorialOverlayConfig(...)` to `tutorialFlowGraph(...)` in `:app`.
2. **Segment-level override:** Pass `overlayConfig = ...` to an individual `segment(...)` inside `tutorialFlowGraph`. `TutorialSegmentHost` merges `settleDelayMs` vs `segmentHandoffSettleDelayMs` and supplies the result via `LocalTutorialOverlayConfig`.
3. **Step-level override:** Set `tapHintOverride` or `tooltipPlacementOverride` on `TutorialTooltipContent` for individual steps (for example, `tapHintOverride = TutorialTapHintEffect.None` on read-only steps).

To add a brand-new scrim, tooltip reveal, or tap-hint animation without modifying `TutorialOverlay`, `TutorialSegmentScaffold`, or any feature screen, implement `TutorialScrimEffect` (Canvas draw-phase), `TutorialTooltipTransition` (`GraphicsLayerScope`), or `TutorialTapHintEffect` and pass it into `TutorialOverlayConfig`.

---

## 3. Persistence, Versioning & Analytics

Each flow is declared with `TutorialFlow` (`:feature:tutorial:domain`) in the module that owns it (for example, `SettingsTutorialFlows.Appearance` in `:feature:settings:ui`, or directly inside `<Flow>TutorialGraph.kt` in `:app` if the flow is not auto-launched from a feature ViewModel):

```kotlin
// :feature:tutorial:domain
data class TutorialFlow(
    val key: String,
    val version: Int,
)

// :feature:settings:ui
object SettingsTutorialFlows {
    val Appearance = TutorialFlow(
        key = "settings_appearance",
        version = 1,
    )
}
```

- `ObserveTutorialCompletedUseCase(flow)` emits `true` when `storedVersion >= flow.version`.
- `CompleteTutorialUseCase(flow)` saves `flow.version` for `flow.key` in Proto DataStore.
- `ResetTutorialsUseCase()` clears all stored progress (useful for a debug/settings reset option).
- **Re-showing after a major redesign:** bump `version` on the feature's `TutorialFlow` constant (e.g., `1 -> 2`). Existing users automatically see the updated tutorial once.
- **Safe persistence & centralized analytics (`TutorialFlowCoordinatorViewModel`):**
  - On final segment completion or flow skip, the coordinator transitions to `Exiting`, awaits `ExitAnimationFinished`, transitions to `Persisting`, awaits `CompleteTutorialUseCase(flow)` (rethrowing `CancellationException`, ignoring non-cancellation persistence errors so the user can still exit), logs `AppAnalyticsEvent.TutorialCompleted(flow.key)` or `AppAnalyticsEvent.TutorialSkipped(flow.key, globalStepAtSkip)` via `AnalyticsTracker`, and only then sets `phase = TutorialFlowPhase.Exited`.

---

## 4. Adding a Tutorial Segment & Flow (5 Steps)

### Step 1: Define the flow (owning feature or `:app`)
Declare a `TutorialFlow(key = "...", version = 1)` constant in the owning feature (`:feature:<name>:ui/tutorial/<Feature>TutorialFlows.kt` if auto-launched, or directly inside `<Flow>TutorialGraph.kt` in `:app` otherwise) — never modify `:feature:tutorial:domain` when adding a new flow.

- A feature `ui` module that provides a tutorial segment only needs `implementation(project(":core:ui"))`.
- Add `implementation(project(":feature:tutorial:domain"))` **only** if that feature's production screen observes `ObserveTutorialCompletedUseCase` for auto-launch (for example, `:feature:settings:ui` observes auto-launch, while `:feature:home:ui` has no `:feature:tutorial:domain` dependency).

### Step 2: Define target keys in `:feature:<name>:ui`
Each screen defines its own target enum implementing `TutorialTargetKey`:

```kotlin
internal enum class PlayerTutorialTarget : TutorialTargetKey {
    PLAY_BUTTON,
    EFFECTS_BUTTON,
}
```

### Step 3: Tag components in stateless `XxxContent`
Attach `Modifier.tutorialTarget(...)` **after** outer `.padding(...)` so the spotlight measures the control itself, not its surrounding margin:

```kotlin
IconButton(
    onClick = { onIntent(PlayerIntent.PlayClicked) },
    modifier = Modifier
        .padding(16.dp)
        .tutorialTarget(PlayerTutorialTarget.PLAY_BUTTON),
) { /* ... */ }
```

- **One key per component across all flows:** If a component is highlighted in multiple tutorial flows (e.g., `PLAYER_SANDBOX` and `SOUND_EFFECTS`), keep a **single** `TutorialTargetKey` on that component. Each segment's step enum links to that shared key in Step 4.

### Step 4: Create the dumb segment (`XxxTutorialViewModel`, `XxxTutorialSegment` & `XxxTutorialScreen`)

1. **Create `XxxTutorialViewModel.kt`** with a standard `@HiltViewModel @Inject constructor()` ViewModel managing sandbox state and action intents (references: [SettingsTutorialViewModel.kt](file:///home/khale27/Workspace/upk-app/feature/settings/ui/src/main/java/com/example/upk/settings/ui/tutorial/SettingsTutorialViewModel.kt) for interactive sample state, [HomeOpenSettingsTutorialViewModel.kt](file:///home/khale27/Workspace/upk-app/feature/home/ui/src/main/java/com/example/upk/home/ui/tutorial/opensettings/HomeOpenSettingsTutorialViewModel.kt) for minimal segments):

```kotlin
enum class PlayerTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    TAP_PLAY(PlayerTutorialTarget.PLAY_BUTTON),
    OPEN_EFFECTS(PlayerTutorialTarget.EFFECTS_BUTTON),
}

internal fun sampleStateForStep(step: PlayerTutorialStep): PlayerUiState = PlayerUiState(
    isPlaying = when (step) {
        PlayerTutorialStep.TAP_PLAY -> false
        PlayerTutorialStep.OPEN_EFFECTS -> true
    },
)

data class PlayerTutorialUiState(
    val activeStep: PlayerTutorialStep? = null,
    val lastActiveStep: PlayerTutorialStep = PlayerTutorialStep.TAP_PLAY,
    val sampleState: PlayerUiState = sampleStateForStep(PlayerTutorialStep.TAP_PLAY),
    val pendingAdvance: Boolean = false,
)

sealed interface PlayerTutorialIntent {
    data class StepChanged(val step: PlayerTutorialStep?) : PlayerTutorialIntent
    data class PlayerAction(val intent: PlayerIntent) : PlayerTutorialIntent
    data object AdvanceConsumed : PlayerTutorialIntent
}

@HiltViewModel
class PlayerTutorialViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerTutorialUiState())
    val uiState: StateFlow<PlayerTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: PlayerTutorialIntent) {
        when (intent) {
            is PlayerTutorialIntent.StepChanged -> handleStepChanged(intent.step)
            is PlayerTutorialIntent.PlayerAction -> handlePlayerAction(intent.intent)
            PlayerTutorialIntent.AdvanceConsumed -> {
                _uiState.update { it.copy(pendingAdvance = false) }
            }
        }
    }

    private fun handleStepChanged(step: PlayerTutorialStep?) {
        _uiState.update { state ->
            when {
                step == state.activeStep -> state
                step == null -> state.copy(activeStep = null)
                else -> state.copy(
                    activeStep = step,
                    lastActiveStep = step,
                    sampleState = sampleStateForStep(step),
                )
            }
        }
    }

    private fun handlePlayerAction(intent: PlayerIntent) {
        _uiState.update { state ->
            val currentStep = state.activeStep ?: return@update state
            val matchesCurrentStep = when (currentStep) {
                PlayerTutorialStep.TAP_PLAY -> intent is PlayerIntent.PlayClicked
                PlayerTutorialStep.OPEN_EFFECTS -> intent is PlayerIntent.EffectsClicked
            }
            if (matchesCurrentStep) {
                state.copy(pendingAdvance = true)
            } else {
                state
            }
        }
    }
}
```

2. **Create `XxxTutorialScreen.kt`** pairing `XxxTutorialSegment : TutorialSegmentEntry` with stateful `XxxTutorialScreen` and stateless `XxxTutorialContent`:

```kotlin
object PlayerTutorialSegment : TutorialSegmentEntry {
    override val stepCount: Int = PlayerTutorialStep.entries.size

    @Composable
    override fun Content(
        controller: TutorialSegmentController,
        modifier: Modifier,
    ) {
        PlayerTutorialScreen(controller = controller, modifier = modifier)
    }
}

@Composable
fun PlayerTutorialScreen(
    controller: TutorialSegmentController,
    modifier: Modifier = Modifier,
    viewModel: PlayerTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentStep = controller.activeStepIndex?.let { PlayerTutorialStep.entries.getOrNull(it) }
    val currentController by rememberUpdatedState(controller)

    LaunchedEffect(currentStep) {
        viewModel.onIntent(PlayerTutorialIntent.StepChanged(currentStep))
    }

    LaunchedEffect(uiState.pendingAdvance) {
        if (uiState.pendingAdvance) {
            viewModel.onIntent(PlayerTutorialIntent.AdvanceConsumed)
            currentController.next()
        }
    }

    PlayerTutorialContent(
        uiState = uiState,
        controller = controller,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
internal fun PlayerTutorialContent(
    uiState: PlayerTutorialUiState,
    controller: TutorialSegmentController,
    onIntent: (PlayerTutorialIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previousLabel = if (controller.canGoBack) {
        stringResource(CoreUiR.string.tutorial_action_previous)
    } else {
        null
    }

    TutorialSegmentScaffold(
        controller = controller,
        steps = PlayerTutorialStep.entries,
        tooltipContent = { step ->
            step.toTooltipContent(
                isFinalStep = controller.isFinalStep,
                progress = controller.progress,
                previousLabel = previousLabel,
            )
        },
        modifier = modifier,
    ) {
        PlayerContent(
            uiState = uiState.sampleState,
            onIntent = { onIntent(PlayerTutorialIntent.PlayerAction(it)) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
```

- **Preserve `lastActiveStep` & `sampleState` on `StepChanged(null)`:** When `TutorialFlowCoordinatorViewModel` enters `Exiting`, `controller.activeStepIndex` becomes `null` while the exit reveal plays. Keeping `lastActiveStep` and `sampleState` untouched on `null` prevents the background UI from jumping back to step 0 during the exit animation, and returning unchanged on `step == state.activeStep` preserves off-step previews across configuration changes.
- Inside `toTooltipContent(isFinalStep, progress, previousLabel)`: pass `previousLabel = previousLabel` (uses `CoreUiR.string.tutorial_action_previous`, i.e., `"Previous"`, **not** `"Back"`), pass `progress = progress`, and set `isFinalStep = isFinalStep` on the segment's final step so `TutorialTooltipCard` automatically renders `:core:ui`'s `"Done"` / `"Next"` and `"Close tutorial"` resources.

### Step 5: Wire nested tutorial graph & coordinator in `:app`
Reference implementation: `AppearanceTutorialGraph` across `app/.../ui/navigation/Destination.kt`, `app/.../ui/navigation/NavigationAnalytics.kt`, `app/.../ui/navigation/graphs/SettingsGraph.kt`, `app/.../ui/navigation/graphs/tutorial/AppearanceTutorialGraph.kt`, `app/.../ui/tutorial/TutorialFlowGraphDsl.kt`, and `app/.../ui/tutorial/TutorialSegmentHost.kt`.

1. **Declare the nested graph & segment routes** in `app/.../ui/navigation/Destination.kt` using `Destination.Graph` (container) and `Destination.Screen` (segments), and register every segment `Destination.Screen` in `RegisteredAnalyticsScreens` and `Destination.Screen.toAnalyticsScreenName()` in `app/.../ui/navigation/NavigationAnalytics.kt` (covered exhaustively by `NavigationAnalyticsTest`).
2. **Create `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt`** using the `tutorialFlowGraph` DSL:

```kotlin
internal fun NavGraphBuilder.appearanceTutorialGraph(
    navController: NavHostController,
) {
    tutorialFlowGraph(
        navController = navController,
        flow = SettingsTutorialFlows.Appearance,
        graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
    ) {
        segment(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
            entry = SettingsTutorialSegment,
        )
        segment(
            route = Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
            entry = HomeOpenSettingsTutorialSegment,
        )
    }
}
```

3. **Shared flow session state & conditional segments (when needed):**
   - Declare a typed `TutorialSessionKey<T>` (e.g., `val SelectedPreviewThemeKey = TutorialSessionKey(name = "preview_theme", defaultValue = ThemeMode.SYSTEM)`).
   - Segments read `controller.session[SelectedPreviewThemeKey]` and update it with `controller.updateSession(SelectedPreviewThemeKey, ...)` (or `controller.clearSession(...)`).
   - Conditional segments pass `isEnabled = { session -> ... }` to `segment(...)`; `TutorialFlowCoordinatorViewModel` automatically skips disabled segments forward/backward and recalculates `totalSteps`, `progress`, `isFinalStep`, and `canGoBack` live.

4. **What `tutorialFlowGraph` + `TutorialSegmentHost` handle automatically:**
   - Derives `startDestination` from the first enabled segment, assigns sequential `segmentIndex` values by declaration order, and reads `stepCount` directly from each `TutorialSegmentEntry`.
   - Configures smooth transitions: `150ms` `fadeIn`/`fadeOut` when entering or exiting the tutorial graph, and `120ms` `fadeIn` over `ExitTransition.KeepUntilTransitionsFinished` for in-flow segment handoffs; `TutorialSegmentHost` supplies `LocalTutorialOverlayConfig` automatically (with `settleDelayMs` vs `segmentHandoffSettleDelayMs`, defaulting to `80L` so the incoming screen finishes cross-fading before its `CornerIris` reveal plays over `360ms` enter / `260ms` exit, or snaps immediately when reduced motion is enabled).
   - Scopes `TutorialFlowCoordinatorViewModel` to `navController.getBackStackEntry(config.graphRoute)`, gates navigation until `ExitAnimationFinished`, navigates between enabled segments via `resolveTutorialSegmentNavigation`, and calls `navController.popBackStack(route = config.graphRoute, inclusive = true)` only once `phase == TutorialFlowPhase.Exited`.
5. **Attach the tutorial graph to its parent feature graph** in `app/.../ui/navigation/graphs/<Feature>Graph.kt` (e.g., calling `appearanceTutorialGraph(navController = navController)` inside `settingsGraph`).
6. **Auto-launch first-time users** by observing `ObserveTutorialCompletedUseCase(<Feature>TutorialFlows.Xxx)` at the entry screen and navigating to `Destination.<Feature>Graph.<Flow>TutorialGraph`.

---

## 5. Conventions & Gotchas

- **One target key per component, even across multiple flows:** `TutorialTargetKey` identifies a UI element on the screen, not a flow. Attach `.tutorialTarget(key)` once; multiple tutorial segments can point to the same key independently.
- **Multi-screen tutorials:**
  - *Within the same feature:* keep a single sandbox screen and switch between stateless `XxxContent` composables inside `Box` using `AnimatedContent` with a fade-only `transitionSpec` (`fadeIn(tween(150)) togetherWith fadeOut(tween(150))` — avoid default `scaleIn` + delay so `boundsInWindow()` stays accurate) so `TutorialOverlay` stays mounted without flicker.
  - *Across different features (single logical flow):*
    - Keep **one** `TutorialFlow` owned by the entry feature (or `:app` graph) rather than adding an extra auto-launched flow on secondary features.
    - Name each secondary feature's segment by its **own capability**, rather than by the calling flow (e.g., `home.ui.tutorial.opensettings.HomeOpenSettingsTutorialScreen`, not a flow-coupled `tutorial/appearance/` package), reusing that screen's shared `XxxTutorialTarget` enum.
    - Keep secondary `:feature:*:ui` modules free of `:feature:tutorial:domain`; segments depend only on `:core:ui` (and `:core:domain` via `api`).
    - Wire all segments inside `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` using the `tutorialFlowGraph` DSL, `TutorialSegmentHost`, and graph-scoped `TutorialFlowCoordinatorViewModel`.
    - Keep `TutorialOverlay` local to each segment screen rather than lifting a global overlay above `NavHost` in `:app`; pass `controller` directly into `TutorialSegmentScaffold` so `TutorialOverlay`'s exit reveal always completes before the coordinator navigates or exits, and let `TutorialSegmentHost` supply `LocalTutorialOverlayConfig` rather than drilling overlay effect or timing parameters through feature screens.
- **Deterministic step snapshots:** Prefer `sampleStateForStep(step)` over manual backward mutations so stepping forward or jumping back from a later segment always produces consistent sample UI.
- **Scroll-to-target:** `Modifier.tutorialTarget` automatically triggers `BringIntoViewRequester` when `TutorialSegmentScaffold` updates `currentStep`; for lazy/custom scrollable containers where an item is not yet composed (`targetBoundsInWindow == null`), pass `onRequestScrollToTarget` to scroll the container before bounds settle.
- **System Back button (`TutorialBackBehavior`):** Defaults to `TutorialBackBehavior.STEP_BACK_OR_DISMISS` (calls `onPreviousClick` when available, otherwise `onDismissClick`); set `TutorialBackBehavior.ALWAYS_DISMISS` when Back should always skip the tutorial.
- **Tooltip copy, localization & TalkBack:** Keep tooltip strings in UI files (`toTooltipContent`), leave `nextLabel` / `closeContentDescription` unset so `TutorialTooltipCard` resolves `:core:ui`'s `strings.xml` using `isFinalStep`, use `CoreUiR.string.tutorial_action_previous` (`"Previous"`, not `"Back"`) to avoid colliding with on-screen Back buttons, and preserve TalkBack semantics (`heading()`, `liveRegion`, `paneTitle`, progress description).
- **Centralized analytics & exhaustive navigation coverage:** Tutorial completion (`tutorial_completed`) and skip (`tutorial_skipped` with 1-based global `step_index`) are emitted by `TutorialFlowCoordinatorViewModel` in `:app`. Screen navigation routes must implement `Destination.Screen` and be registered in `NavigationAnalytics.kt` (`RegisteredAnalyticsScreens` + `toAnalyticsScreenName()`).
- **Circle vs RoundedRect cutouts:** Set `cutoutShape = SpotlightShape.Circle` on `TutorialTooltipContent` for circular buttons; `TutorialOverlay` morphs the corner radius smoothly between steps.

---

## 6. Running Tutorial Tests

```bash
./gradlew :core:domain:testDebugUnitTest
./gradlew :core:ui:testDebugUnitTest
./gradlew :core:analytics:testDebugUnitTest
./gradlew :feature:tutorial:domain:testDebugUnitTest
./gradlew :feature:tutorial:data:testDebugUnitTest
./gradlew :feature:settings:ui:testDebugUnitTest
./gradlew :feature:home:ui:testDebugUnitTest
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug :app:assembleDebug
./gradlew :app:compileDebugAndroidTestKotlin :core:ui:compileDebugAndroidTestKotlin :feature:settings:ui:compileDebugAndroidTestKotlin :feature:home:ui:compileDebugAndroidTestKotlin
./gradlew :core:ui:connectedDebugAndroidTest   # requires an emulator or device
```
