# Interactive Tutorial (Spotlight Overlay) Guide

Concise developer reference for building interactive, step-by-step spotlight tutorials in the UPK app using the **Singleton Coroutine `StateFlow` Session Manager + `TutorialSegmentEntry`** architecture.

---

## 1. Architecture Overview

The tutorial runtime keeps all active flow state (session lifecycle, cursor position, transition phase, exit gating, conditional segments, shared session, persistence, and analytics) inside `:feature:tutorial:data`'s `@Singleton` `TutorialFlowSessionManagerImpl`, while segment ViewModels observe and control their own segment slice directly through `:core:domain`'s `TutorialFlowController` — without passing controllers through Compose or bridging ViewModels with `LaunchedEffect`:

```mermaid
flowchart LR
    App[":app<br/>tutorialFlowGraph DSL +<br/>TutorialFlowHostViewModel"] --> TutDomain[":feature:tutorial:domain<br/>TutorialFlow + SessionManager + UseCases"]
    App --> FeatureUi[":feature:&lt;name&gt;:ui<br/>XxxTutorialSegment (TutorialSegmentEntry)"]
    FeatureUi --> CoreUi[":core:ui<br/>TutorialSegmentEntry + Scaffold + Overlay"]
    CoreUi --> CoreDomain[":core:domain<br/>TutorialFlowController + Contracts + Session Keys"]
    FeatureUi -. "only if auto-launching" .-> TutDomain
    TutData[":feature:tutorial:data<br/>@Singleton TutorialFlowSessionManagerImpl +<br/>Proto DataStore + Hilt @Binds"] --> TutDomain
    TutData --> Analytics[":core:analytics<br/>TutorialCompleted / TutorialSkipped"]
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:app` | `com.example.upk.ui.navigation`, `com.example.upk.ui.navigation.graphs.tutorial`, `com.example.upk.ui.tutorial` | Shared navigation infrastructure (`Destination`, `NavigationAnalytics`, `UpkNavHost`), flow-specific `<Flow>TutorialGraph` builders, `TutorialFlowGraphDsl`, `NavGraph`-scoped `TutorialFlowHostViewModel` lifecycle anchor, and `TutorialSegmentHost` |
| `:core:domain` | `com.example.upk.core.domain.tutorial` | Pure-Kotlin contracts (`TutorialTargetKey`, `TutorialSegmentStep`, `TutorialSegmentId`, `TutorialSegmentSnapshot`, `TutorialFlowController`) and typed shared session contracts (`TutorialSessionKey`, `TutorialSessionSnapshot`) re-exported via `api` by `:core:ui` and `:feature:tutorial:domain` |
| `:core:ui` | `com.example.upk.core.ui.tutorial` | Reusable overlay UI kit: `TutorialSegmentEntry`, `TutorialSegmentScaffold`, `TutorialOverlay`, `TutorialOverlayConfig`, `TutorialMotionSpec`, `LocalTutorialOverlayConfig`, extensible effect strategies (`TutorialScrimEffect`, `TutorialTooltipTransition`, `TutorialTapHintEffect`), `TutorialTooltipPlacement`, `TutorialBackBehavior`, `TutorialOverlayTiming`, `BringIntoView`-backed target tracking, touch blocker, `TutorialProgress`, localized navigation `strings.xml`, and TalkBack accessibility semantics |
| `:core:analytics` | `com.example.upk.core.analytics` | `AppAnalyticsEvent.TutorialCompleted(flowKey)` (`"tutorial_completed"`) and `AppAnalyticsEvent.TutorialSkipped(flowKey, stepIndex)` (`"tutorial_skipped"`) |
| `:feature:tutorial:domain` | `com.example.upk.tutorial.domain` | `TutorialFlow`, `TutorialFlowRuntimeModels` (`TutorialFlowState`, `TutorialFlowPhase`, `TutorialCursor`, `TutorialSegmentDescriptor`), `TutorialFlowSessionManager`, `TutorialRepository`, and use cases (`ObserveTutorialCompletedUseCase`, `CompleteTutorialUseCase`, `ResetTutorialsUseCase`) |
| `:feature:tutorial:data` | `com.example.upk.tutorial.data` | `@Singleton` `TutorialFlowSessionManagerImpl`, Proto DataStore (`tutorial_preferences.pb`) storing `map<string, int32> completed_versions`, Hilt `@Binds` for `TutorialFlowSessionManager` & `TutorialFlowController` |
| `:feature:<name>:ui` | `com.example.upk.<name>.ui.tutorial` | Isolated dumb segment (`XxxTutorialSegment : TutorialSegmentEntry` + `XxxTutorialScreen(modifier, viewModel)` + `@HiltViewModel` `XxxTutorialViewModel @Inject constructor(flowController)` reusing stateless `XxxContent`); depends on `:core:ui`, and on `:feature:tutorial:domain` only if the production screen auto-launches via `ObserveTutorialCompletedUseCase` |

### Core Pattern: Singleton Coroutine `StateFlow` + `TutorialSegmentEntry`

Do **not** mix `if (isTutorial)` flags into production ViewModels, do **not** duplicate flow step indices or exit flags inside feature segments, and do **not** drill controllers through Compose screens. Instead:

1. Split the feature screen into a stateful `XxxScreen(viewModel)` and a stateless `XxxContent(uiState, onIntent)`.
2. Attach `Modifier.tutorialTarget(...)` inside `XxxContent`. When rendered normally (outside a tutorial), the modifier is a no-op; inside a tutorial, it tracks window bounds and registers a `BringIntoViewRequester`.
3. Build an isolated **dumb segment** in the feature's `ui` module:
   - Always pair the segment with a standard `@HiltViewModel class XxxTutorialViewModel @Inject constructor(private val flowController: TutorialFlowController) : ViewModel()` (`XxxTutorialUiState` + `XxxTutorialIntent` + `onIntent`) regardless of how simple the screen's sandbox state is — never use `@AssistedFactory` or duplicate coordinator step-index/exit state machines.
   - Declare a step enum implementing `TutorialSegmentStep` and expose a singleton `XxxTutorialSegment : TutorialSegmentEntry` pairing `id: TutorialSegmentId` and `stepCount` (`XxxTutorialStep.entries.size`) with `Content(modifier)`.
   - Inside `init`, collect `flowController.observeSegment(XxxTutorialSegment.id).distinctUntilChanged()` and branch explicitly on sealed `TutorialSegmentSnapshot` (`Active`, `Exiting`, `Inactive`) to project `stepIndex`, `currentGlobalStep`, `totalSteps`, `canGoBack`, and `isFinalStep` into `XxxTutorialUiState`. On `Exiting` or `Inactive`, clear the active step while preserving `sampleState` so the background UI does not flash; on `Active`, preserve `sampleState` when the step is unchanged so off-step previews survive configuration changes.
   - Forward `NextClicked`, `PreviousClicked`, `SkipClicked`, `ExitAnimationFinished`, and matching feature actions directly to `flowController` inside the ViewModel.
   - Split `XxxTutorialScreen(modifier, viewModel = hiltViewModel())` (exact same signature shape as production `XxxScreen`) and stateless `internal XxxTutorialContent(uiState, onIntent, modifier)` wrapping stateless `XxxContent` in `TutorialSegmentScaffold(...)`.
   - **Never** inject `CompleteTutorialUseCase` or reference `TutorialFlow` inside a segment ViewModel.
4. Orchestrate the flow from `:app` using `tutorialFlowGraph` DSL and `TutorialFlowHostViewModel` scoped to the nested navigation graph (`<Flow>TutorialGraph`):
   - `TutorialFlowHostViewModel` starts a `sessionId` on `TutorialFlowSessionManager` in `init` and clears only its own `sessionId` in `onCleared()` (making system back, re-entry, and rapid close/reopen safe on top of the `@Singleton` runtime).
   - `TutorialFlowSessionManagerImpl` (`@Singleton` in `:feature:tutorial:data`) owns `TutorialFlowPhase` (`Idle`, `Active(cursor)`, `Exiting(fromSegmentIndex, fromStepIndex, pending)`, `Persisting`, `Exited`), shared `TutorialSessionSnapshot`, conditional segment predicates (`isEnabled`), unified global `TutorialProgress`, `canGoBack`, `isFinalStep`, `isSegmentTransition`, `CompleteTutorialUseCase`, and tutorial analytics (`TutorialCompleted`, `TutorialSkipped`).
   - Enters `TutorialFlowPhase.Exiting` when advancing past a segment's last step, stepping back past step `0`, or skipping — emitting `TutorialSegmentSnapshot.Exiting` for the outgoing segment so `TutorialOverlay` runs its reverse exit animation before `onExitAnimationFinished(segmentId)` commits navigation or `Persisting -> Exited`.
   - Awaits `CompleteTutorialUseCase(flow)` **before** transitioning to `TutorialFlowPhase.Exited`, so `popBackStack` never destroys `TutorialFlowHostViewModel` or triggers `clear` mid-DataStore write.

---

## 2. How `:core:ui` Tutorial Kit Works

```text
TutorialSegmentHost (:app)                   // anchors TutorialFlowHostViewModel + LocalTutorialOverlayConfig
 └── XxxTutorialSegment.Content(modifier)
      └── XxxTutorialScreen()                // collects viewModel.uiState via collectAsStateWithLifecycle()
           └── TutorialSegmentScaffold(...)  // Box + LocalTutorialOverlayState + BringIntoView
                ├── XxxContent(...)          // registers bounds & BringIntoViewRequester via tutorialTarget(key)
                └── TutorialOverlay(...)     // reads LocalTutorialOverlayConfig + overlayState.boundsFor(activeKey)
                     ├── SpotlightScrim      // darkens screen & draws TutorialScrimEffect (CornerIris, Fade, ExpandFromTarget, ...)
                     ├── TutorialTouchBlocker // blocks touches outside the cutout (4-rect Layout)
                     ├── TutorialTapHintEffect // renders step override or config tap hint (PulseRipple, None, ...)
                     └── TutorialTooltipCard // M3 card positioned by computeTooltipTopPx + TutorialTooltipTransition
```

### Public API (`com.example.upk.core.domain.tutorial` & `com.example.upk.core.ui.tutorial`)

| File | Role |
| --- | --- |
| `TutorialTargetKey.kt` (`:core:domain`) | Marker interface implemented by each feature's target enum |
| `TutorialSegmentId.kt` (`:core:domain`) | Inline value class identifying each segment inside a flow |
| `TutorialSegmentStep.kt` (`:core:domain`) | Contract for a step within a feature segment (`val targetKey: TutorialTargetKey`), decoupled from `TutorialFlow` |
| `TutorialFlowController.kt` (`:core:domain`) | Consumer interface (`observeSegment`, `next`, `previous`, `skip`, `onExitAnimationFinished`, `updateSession`, `clearSession`) and sealed `TutorialSegmentSnapshot` (`Inactive`, `Active`, `Exiting`) |
| `TutorialSessionKey.kt` (`:core:domain`) | Typed reference-equality key (`TutorialSessionKey<T>`) and immutable `TutorialSessionSnapshot` for shared flow state |
| `TutorialSegmentEntry.kt` (`:core:ui`) | Declares `TutorialSegmentEntry` (`id: TutorialSegmentId`, `stepCount: Int`, and `@Composable fun Content(modifier: Modifier)`) |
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
| `TutorialOverlayTiming.kt` (`effect/`) | Exports `DEFAULT_TUTORIAL_SETTLE_DELAY_MS` (`32L`), `SEGMENT_HANDOFF_SETTLE_DELAY_MS` (`32L`), `DEFAULT_TUTORIAL_REVEAL_DURATION_MS` (`360`), `DEFAULT_TUTORIAL_EXIT_REVEAL_DURATION_MS` (`260`), step transition constants, `resolveTutorialSettleDelayMs(isSegmentTransition)`, and `shouldSnapOverlayTransition(...)` |
| `TutorialOverlayState.kt` (`state/`) | Holds registered target bounds and `BringIntoViewRequester` instances, `rememberTutorialOverlayState()`, `bringIntoView(targetKey)`, `LocalTutorialOverlayState` |
| `TutorialTargetModifier.kt` | `Modifier.tutorialTarget(targetKey, enabled)` — attaches `BringIntoViewRequester`, reports `boundsInWindow()`, and cleans up on dispose |
| `TutorialSegmentScaffold.kt` | Shared scaffold reading `LocalTutorialOverlayConfig` by default, forwarding `onExitAnimationFinished` directly from `TutorialOverlay`, and centralizing `LocalTutorialOverlayState`, automatic `bringIntoView`, and `Box` |
| `TutorialOverlay.kt` | Thin orchestrator delegating lifecycle/reveal animations to `rememberTutorialOverlayMotionState`, reading `TutorialOverlayConfig` (defaulting to `LocalTutorialOverlayConfig.current`), positioning the tooltip via `computeTooltipTopPx`, and rendering the 4 strategy-backed overlay layers |
| `res/values/strings.xml` | Shared strings (`tutorial_action_previous`, `tutorial_action_next`, `tutorial_action_done`, `tutorial_action_close`, `tutorial_progress_content_description`, `tutorial_overlay_pane_title`) |

### Internal Components (`internal` to `:core:ui`)

| File | Role |
| --- | --- |
| `state/TutorialOverlayMotionState.kt` | Owns `settledBounds`, `settledContent`, `isExiting`, `rememberSaveable` replay guard, reduced-motion resolution, and coordinated enter/exit `Animatable` progression |
| `component/SpotlightScrim.kt` | Thin `Canvas` delegating draw-phase clipped rendering to the active `TutorialScrimEffect` |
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
- **Safe persistence & centralized analytics (`TutorialFlowSessionManagerImpl`):**
  - On final segment completion or flow skip, `TutorialFlowSessionManagerImpl` transitions to `Exiting`, awaits `onExitAnimationFinished(segmentId)`, transitions to `Persisting`, awaits `CompleteTutorialUseCase(flow)` on `@ApplicationScope` (rethrowing `CancellationException`, ignoring non-cancellation persistence errors so the user can still exit), logs `AppAnalyticsEvent.TutorialCompleted(flow.key)` or `AppAnalyticsEvent.TutorialSkipped(flow.key, globalStepAtSkip)` via `AnalyticsTracker`, and only then sets `phase = TutorialFlowPhase.Exited` (guarded by `sessionId` so clearing/restarting invalidates stale writes).

---

## 4. Adding a Tutorial Segment & Flow (5 Steps)

### Step 1: Define the flow (owning feature or `:app`)

Declare a `TutorialFlow(key = "...", version = 1)` constant in the owning feature (`:feature:<name>:ui/tutorial/<Feature>TutorialFlows.kt` if auto-launched, or directly inside `<Flow>TutorialGraph.kt` in `:app` otherwise) — never modify `:feature:tutorial:domain` when adding a new flow.

- A feature `ui` module that provides a tutorial segment only needs `implementation(project(":core:ui"))` (which re-exports `:core:domain` and `TutorialFlowController`).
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

1. **Create `XxxTutorialViewModel.kt`** injecting `TutorialFlowController` directly via `@HiltViewModel @Inject constructor(private val flowController: TutorialFlowController)` (references: [SettingsTutorialViewModel.kt](../feature/settings/ui/src/main/java/com/example/upk/settings/ui/tutorial/SettingsTutorialViewModel.kt) for interactive sample state, [HomeOpenSettingsTutorialViewModel.kt](../feature/home/ui/src/main/java/com/example/upk/home/ui/tutorial/opensettings/HomeOpenSettingsTutorialViewModel.kt) for minimal segments):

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
       val sampleState: PlayerUiState = sampleStateForStep(PlayerTutorialStep.TAP_PLAY),
       val progress: TutorialProgress? = null,
       val canGoBack: Boolean = false,
       val isFinalStep: Boolean = false,
   )

   sealed interface PlayerTutorialIntent {
       data class PlayerAction(val intent: PlayerIntent) : PlayerTutorialIntent
       data object NextClicked : PlayerTutorialIntent
       data object PreviousClicked : PlayerTutorialIntent
       data object SkipClicked : PlayerTutorialIntent
       data object ExitAnimationFinished : PlayerTutorialIntent
   }

   @HiltViewModel
   class PlayerTutorialViewModel @Inject constructor(
       private val flowController: TutorialFlowController,
   ) : ViewModel() {

       private val _uiState = MutableStateFlow(PlayerTutorialUiState())
       val uiState: StateFlow<PlayerTutorialUiState> = _uiState.asStateFlow()

       init {
           observeSegment()
       }

       fun onIntent(intent: PlayerTutorialIntent) {
           when (intent) {
               is PlayerTutorialIntent.PlayerAction -> handlePlayerAction(intent.intent)
               PlayerTutorialIntent.NextClicked -> flowController.next(PlayerTutorialSegment.id)
               PlayerTutorialIntent.PreviousClicked -> flowController.previous(PlayerTutorialSegment.id)
               PlayerTutorialIntent.SkipClicked -> flowController.skip(PlayerTutorialSegment.id)
               PlayerTutorialIntent.ExitAnimationFinished -> {
                   flowController.onExitAnimationFinished(PlayerTutorialSegment.id)
               }
           }
       }

       private fun observeSegment() {
           viewModelScope.launch {
               flowController.observeSegment(PlayerTutorialSegment.id)
                   .distinctUntilChanged()
                   .collect { snapshot ->
                       when (snapshot) {
                           is TutorialSegmentSnapshot.Active -> showStep(snapshot)
                           TutorialSegmentSnapshot.Exiting -> clearActiveStep()
                           TutorialSegmentSnapshot.Inactive -> clearActiveStep()
                       }
                   }
           }
       }

       private fun showStep(snapshot: TutorialSegmentSnapshot.Active) {
           val step = PlayerTutorialStep.entries.getOrNull(snapshot.stepIndex)
           if (step == null) {
               clearActiveStep()
               return
           }
           val progress = TutorialProgress(
               currentStep = snapshot.currentGlobalStep,
               totalSteps = snapshot.totalSteps,
           )
           _uiState.update { state ->
               val nextSampleState = if (step == state.activeStep) {
                   state.sampleState
               } else {
                   sampleStateForStep(step)
               }
               state.copy(
                   activeStep = step,
                   sampleState = nextSampleState,
                   progress = progress,
                   canGoBack = snapshot.canGoBack,
                   isFinalStep = snapshot.isFinalStep,
               )
           }
       }

       private fun clearActiveStep() {
           _uiState.update { state ->
               state.copy(
                   activeStep = null,
                   progress = null,
                   canGoBack = false,
                   isFinalStep = false,
               )
           }
       }

       private fun handlePlayerAction(intent: PlayerIntent) {
           val currentStep = _uiState.value.activeStep ?: return
           val matchesCurrentStep = when (currentStep) {
               PlayerTutorialStep.TAP_PLAY -> intent is PlayerIntent.PlayClicked
               PlayerTutorialStep.OPEN_EFFECTS -> intent is PlayerIntent.EffectsClicked
           }
           if (matchesCurrentStep) {
               flowController.next(PlayerTutorialSegment.id)
           }
       }
   }
   ```

2. **Create `XxxTutorialScreen.kt`** pairing `XxxTutorialSegment : TutorialSegmentEntry` with stateful `XxxTutorialScreen` and stateless `XxxTutorialContent`:

   ```kotlin
   object PlayerTutorialSegment : TutorialSegmentEntry {
       override val id: TutorialSegmentId = TutorialSegmentId("player_sandbox")
       override val stepCount: Int = PlayerTutorialStep.entries.size

       @Composable
       override fun Content(modifier: Modifier) {
           PlayerTutorialScreen(modifier = modifier)
       }
   }

   @Composable
   fun PlayerTutorialScreen(
       modifier: Modifier = Modifier,
       viewModel: PlayerTutorialViewModel = hiltViewModel(),
   ) {
       val uiState by viewModel.uiState.collectAsStateWithLifecycle()

       PlayerTutorialContent(
           uiState = uiState,
           onIntent = viewModel::onIntent,
           modifier = modifier,
       )
   }

   @Composable
   internal fun PlayerTutorialContent(
       uiState: PlayerTutorialUiState,
       onIntent: (PlayerTutorialIntent) -> Unit,
       modifier: Modifier = Modifier,
   ) {
       val previousLabel = if (uiState.canGoBack) {
           stringResource(CoreUiR.string.tutorial_action_previous)
       } else {
           null
       }

       TutorialSegmentScaffold(
           currentStep = uiState.activeStep,
           tooltipContent = { step ->
               step.toTooltipContent(
                   isFinalStep = uiState.isFinalStep,
                   progress = uiState.progress,
                   previousLabel = previousLabel,
               )
           },
           onNextClick = { onIntent(PlayerTutorialIntent.NextClicked) },
           onDismissClick = { onIntent(PlayerTutorialIntent.SkipClicked) },
           canGoBack = uiState.canGoBack,
           onPreviousClick = { onIntent(PlayerTutorialIntent.PreviousClicked) },
           onExitAnimationFinished = { onIntent(PlayerTutorialIntent.ExitAnimationFinished) },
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

- **Preserve `sampleState` on `Exiting` / `Inactive`:** When `TutorialFlowSessionManagerImpl` enters `Exiting`, `observeSegment(...)` emits `TutorialSegmentSnapshot.Exiting` while the exit reveal plays. Keeping `sampleState` untouched in `clearActiveStep()` prevents the background UI from jumping back to step 0 during the exit animation, and preserving `sampleState` when `step == state.activeStep` keeps off-step previews intact across configuration changes or session updates.
- Inside `toTooltipContent(isFinalStep, progress, previousLabel)`: pass `previousLabel = previousLabel` (uses `CoreUiR.string.tutorial_action_previous`, i.e., `"Previous"`, **not** `"Back"`), pass `progress = progress`, and set `isFinalStep = isFinalStep` on the segment's final step so `TutorialTooltipCard` automatically renders `:core:ui`'s `"Done"` / `"Next"` and `"Close tutorial"` resources.

### Step 5: Wire nested tutorial graph in `:app`

Reference implementation: `AppearanceTutorialGraph` across `app/.../ui/navigation/Destination.kt`, `app/.../ui/navigation/NavigationAnalytics.kt`, `app/.../ui/navigation/graphs/SettingsGraph.kt`, `app/.../ui/navigation/graphs/tutorial/AppearanceTutorialGraph.kt`, `app/.../ui/tutorial/TutorialFlowGraphDsl.kt`, `app/.../ui/tutorial/TutorialFlowHostViewModel.kt`, and `app/.../ui/tutorial/TutorialSegmentHost.kt`.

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
   - ViewModels read `snapshot.session[SelectedPreviewThemeKey]` when `snapshot is TutorialSegmentSnapshot.Active` in `observeSegment(...)` and update it directly via `flowController.updateSession(SelectedPreviewThemeKey, ...)` / `flowController.clearSession(...)`.
   - Conditional segments pass `isEnabled = { session -> ... }` to `segment(...)`; `TutorialFlowSessionManagerImpl` automatically skips disabled segments forward/backward and recalculates `totalSteps`, `currentGlobalStep`, `isFinalStep`, and `canGoBack` live.

4. **What `tutorialFlowGraph` + `TutorialSegmentHost` handle automatically:**
   - Derives `startDestination` from the first enabled segment, assigns sequential `segmentIndex` values by declaration order, and reads `id` and `stepCount` directly from each `TutorialSegmentEntry`.
   - Configures smooth transitions: `150ms` `fadeIn`/`fadeOut` when entering or exiting the tutorial graph (override `enterTransitionDurationMs = 0` paired with `ExitTransition.KeepUntilTransitionsFinished` / `EnterTransition.None` on the host screen when the first segment shares its layout, as in `SettingsGraph` → `AppearanceTutorialGraph`), and `120ms` `fadeIn` over `ExitTransition.KeepUntilTransitionsFinished` for in-flow segment handoffs; `TutorialSegmentHost` supplies `LocalTutorialOverlayConfig` automatically (with `settleDelayMs` vs `segmentHandoffSettleDelayMs`, defaulting to `32L` so the incoming screen finishes cross-fading before its `CornerIris` reveal plays over `360ms` enter / `260ms` exit, or snaps immediately when reduced motion is enabled).
   - Scopes `TutorialFlowHostViewModel` to `navController.getBackStackEntry(config.graphRoute)` to start the singleton session on entry and `clear(sessionId)` on graph exit, collects `TutorialFlowSessionManager.state`, navigates between enabled segments via `resolveTutorialSegmentNavigation`, and calls `navController.popBackStack(route = config.graphRoute, inclusive = true)` only once `phase == TutorialFlowPhase.Exited` for the active `sessionId`.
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
    - Keep secondary `:feature:*:ui` modules free of `:feature:tutorial:domain`; segments depend only on `:core:ui` (which re-exports `:core:domain` and `TutorialFlowController`).
    - Wire all segments inside `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` using the `tutorialFlowGraph` DSL, `TutorialSegmentHost`, and `TutorialFlowHostViewModel`.
    - Keep `TutorialOverlay` local to each segment screen rather than lifting a global overlay above `NavHost` in `:app`; forward `ExitAnimationFinished` to `TutorialFlowController` so `TutorialOverlay`'s exit reveal always completes before `TutorialFlowSessionManagerImpl` transitions to the next segment or `Persisting -> Exited`, and let `TutorialSegmentHost` supply `LocalTutorialOverlayConfig` rather than drilling overlay effect or timing parameters through feature screens.
- **Deterministic step snapshots:** Prefer `sampleStateForStep(step)` over manual backward mutations so stepping forward or jumping back from a later segment always produces consistent sample UI.
- **Scroll-to-target:** `Modifier.tutorialTarget` automatically triggers `BringIntoViewRequester` when `TutorialSegmentScaffold` updates `currentStep`; for lazy/custom scrollable containers where an item is not yet composed (`targetBoundsInWindow == null`), pass `onRequestScrollToTarget` to scroll the container before bounds settle.
- **System Back button (`TutorialBackBehavior`):** Defaults to `TutorialBackBehavior.STEP_BACK_OR_DISMISS` (calls `onPreviousClick` when available, otherwise `onDismissClick`); set `TutorialBackBehavior.ALWAYS_DISMISS` when Back should always skip the tutorial.
- **Tooltip copy, localization & TalkBack:** Keep tooltip strings in UI files (`toTooltipContent`), leave `nextLabel` / `closeContentDescription` unset so `TutorialTooltipCard` resolves `:core:ui`'s `strings.xml` using `isFinalStep`, use `CoreUiR.string.tutorial_action_previous` (`"Previous"`, not `"Back"`) to avoid colliding with on-screen Back buttons, and preserve TalkBack semantics (`heading()`, `liveRegion`, `paneTitle`, progress description).
- **Centralized analytics & exhaustive navigation coverage:** Tutorial completion (`tutorial_completed`) and skip (`tutorial_skipped` with 1-based global `step_index`) are emitted by `TutorialFlowSessionManagerImpl` in `:feature:tutorial:data`. Screen navigation routes must implement `Destination.Screen` and be registered in `NavigationAnalytics.kt` (`RegisteredAnalyticsScreens` + `toAnalyticsScreenName()`).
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
```
