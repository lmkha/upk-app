# Interactive Tutorial (Spotlight Overlay) Guide

Concise developer reference for building interactive, step-by-step spotlight tutorials in the UPK app using the **Graph-Scoped Flow Coordinator + Dumb Segment** architecture.

---

## 1. Architecture Overview

The tutorial system separates flow orchestration (`:app`) from screen-level sandbox UI (`:feature:<name>:ui`) while sharing pure contracts in `:core:domain` and overlay primitives in `:core:ui`:

```mermaid
flowchart LR
    App[":app<br/>&lt;Flow&gt;TutorialGraph +<br/>TutorialFlowCoordinatorViewModel"] --> FeatureUi[":feature:&lt;name&gt;:ui<br/>XxxContent + XxxTutorialScreen (Segment)"]
    App --> TutDomain[":feature:tutorial:domain<br/>TutorialFlow + UseCases"]
    App --> Analytics[":core:analytics<br/>TutorialCompleted / TutorialSkipped"]
    FeatureUi --> CoreUi[":core:ui<br/>Tutorial UI Kit"]
    CoreUi --> CoreDomain[":core:domain<br/>TutorialTargetKey + Segment Contracts"]
    FeatureUi -. "only if auto-launching" .-> TutDomain
    TutData[":feature:tutorial:data<br/>Proto DataStore + Hilt @Binds"] --> TutDomain
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:app` | `com.example.upk.ui.navigation`, `com.example.upk.ui.navigation.graphs.tutorial`, `com.example.upk.ui.tutorial` | Shared navigation infrastructure (`Destination`, `NavigationAnalytics`, `UpkNavHost`), flow-specific `<Flow>TutorialGraph` builders, and shared tutorial runtime (`TutorialFlowCoordinatorViewModel`, `TutorialSegmentHost`) |
| `:core:domain` | `com.example.upk.core.domain.tutorial` | Pure-Kotlin contracts `TutorialTargetKey`, `TutorialSegmentStep`, and `TutorialSegmentExit` (`COMPLETED`, `SKIPPED`, `PREVIOUS`) exposed via `api` by `:core:ui` and `:feature:tutorial:domain` |
| `:core:ui` | `com.example.upk.core.ui.tutorial` | Reusable overlay UI kit (target tracking, spotlight scrim, touch blocker, tap hint, `TutorialProgress`, tooltip card with optional progress indicator and previous button) |
| `:core:analytics` | `com.example.upk.core.analytics` | `AppAnalyticsEvent.TutorialCompleted(flowKey)` (`"tutorial_completed"`) and `AppAnalyticsEvent.TutorialSkipped(flowKey, stepIndex)` (`"tutorial_skipped"`) |
| `:feature:tutorial:domain` | `com.example.upk.tutorial.domain` | `TutorialFlow`, `TutorialRepository`, and use cases (`ObserveTutorialCompletedUseCase`, `CompleteTutorialUseCase`, `ResetTutorialsUseCase`) |
| `:feature:tutorial:data` | `com.example.upk.tutorial.data` | Proto DataStore (`tutorial_preferences.pb`) storing `map<string, int32> completed_versions`, Hilt bindings |
| `:feature:<name>:ui` | `com.example.upk.<name>.ui.tutorial` | Isolated dumb segment (`XxxTutorialScreen` + `XxxTutorialViewModel` reusing stateless `XxxContent`); depends on `:core:ui`, and on `:feature:tutorial:domain` only if the production screen auto-launches via `ObserveTutorialCompletedUseCase` |

### Core Pattern: Graph-Scoped Flow Coordinator + Isolated Dumb Segment

Do **not** mix `if (isTutorial)` flags into production ViewModels. Instead:

1. Split the feature screen into a stateful `XxxScreen(viewModel)` and a stateless `XxxContent(uiState, onIntent)`.
2. Attach `Modifier.tutorialTarget(...)` inside `XxxContent`. When rendered normally (outside a tutorial), the modifier is a no-op.
3. Build an isolated **dumb segment** (`XxxTutorialScreen` + `XxxTutorialViewModel`) in the feature's `ui` module:
   - Owns only local sample state, forward/backward local step progression, and reporting `currentStepIndex` changes and `TutorialSegmentExit` (`COMPLETED`, `SKIPPED`, `PREVIOUS`).
   - **Never** injects `CompleteTutorialUseCase`, **never** references `TutorialFlow`, and **never** knows whether it is the first, middle, or final segment in a flow.
4. Orchestrate the flow from `:app` using `TutorialFlowCoordinatorViewModel` scoped to a nested navigation graph (`<Flow>TutorialGraph`):
   - Acts as the sole owner of `CompleteTutorialUseCase` and tutorial analytics (`TutorialCompleted`, `TutorialSkipped`).
   - Computes global `TutorialProgress` (`currentStep / totalSteps`), `isFinalSegment`, `canGoBack`, and `enterAtLastStep` across all segments in the flow.
   - Awaits `CompleteTutorialUseCase(flow)` **before** setting `isFlowExited = true`, so `popBackStack` never destroys the `NavBackStackEntry` and cancels `viewModelScope` mid-DataStore write.

---

## 2. How `:core:ui` Tutorial Kit Works

```text
XxxTutorialScreen
 └── CompositionLocalProvider(LocalTutorialOverlayState provides overlayState)
      └── Box
           ├── XxxContent(...)                  // registers target bounds via Modifier.tutorialTarget(key)
           └── TutorialOverlay(...)             // reads overlayState.boundsFor(activeKey)
                ├── SpotlightScrim              // darkens screen & cuts out animated spotlight hole
                ├── TutorialTouchBlocker        // blocks touches outside the cutout (4-rect Layout)
                ├── TapHintIndicator            // pulsing ripple centered on the target
                └── TutorialTooltipCard         // M3 card with title, body, progress, Previous & Next/Done
```

### Public API (`com.example.upk.core.domain.tutorial` & `com.example.upk.core.ui.tutorial`)

| File | Role |
| --- | --- |
| `TutorialTargetKey.kt` (`:core:domain`) | Marker interface implemented by each feature's target enum |
| `TutorialSegmentStep.kt` (`:core:domain`) | Contract for a step within a feature segment (`val targetKey: TutorialTargetKey`), decoupled from `TutorialFlow` |
| `TutorialSegmentExit.kt` (`:core:domain`) | Uniform segment exit outcomes: `COMPLETED`, `SKIPPED`, `PREVIOUS` |
| `TutorialProgress.kt` | One-based global step progress (`currentStep`, `totalSteps`) with invariant checks |
| `TutorialOverlayState.kt` | Holds registered target bounds (`boundsFor`), `rememberTutorialOverlayState()`, `LocalTutorialOverlayState` (`register`/`unregister` and constructor are `internal`) |
| `TutorialTargetModifier.kt` | `Modifier.tutorialTarget(targetKey, enabled)` — reports `boundsInWindow()` and cleans up on dispose |
| `TutorialOverlay.kt` | Orchestrates scrim, touch blocker, tap hint, tooltip auto-placement, step animations, optional `onPreviousClick`, and `BackHandler` |
| `TutorialTooltipContent.kt` | UI model for a step (`title`, `description`, `nextLabel`, `closeContentDescription`, `touchMode`, `cutoutShape`, `previousLabel`, `progress`) |
| `SpotlightShape.kt` | `SpotlightShape.RoundedRect(cornerRadius)` or `SpotlightShape.Circle` |
| `TutorialTouchMode.kt` | `PASS_THROUGH_TARGET` (user can tap the highlighted control) or `INTERCEPT_ALL` (tooltip-only step) |

### Internal Components (`internal` to `:core:ui`)

| File | Role |
| --- | --- |
| `SpotlightScrim.kt` | `Canvas` using `CompositingStrategy.Offscreen` + `BlendMode.Clear` |
| `TutorialTouchBlocker.kt` | Custom 4-rect `Layout` (Top/Bottom/Left/Right) around `targetRect` so real touches pass through the hole |
| `TapHintIndicator.kt` | Pulsing ripple at the spotlight center (no touch interception) |
| `TutorialTooltipCard.kt` | Material 3 tooltip card with title, description, close button, optional `"${progress.currentStep} / ${progress.totalSteps}"` indicator, optional `previousLabel` `TextButton`, and action `Button` |

---

## 3. Persistence, Versioning & Analytics

Each flow is declared in `TutorialFlow` (`:feature:tutorial:domain`):

```kotlin
enum class TutorialFlow(val key: String, val version: Int) {
    PLAYER_SANDBOX(key = "player_sandbox", version = 1),
    SOUND_EFFECTS(key = "sound_effects", version = 1),
    SETTINGS_APPEARANCE(key = "settings_appearance", version = 1),
}
```

- `ObserveTutorialCompletedUseCase(flow)` emits `true` when `storedVersion >= flow.version`.
- `CompleteTutorialUseCase(flow)` saves `flow.version` for `flow.key` in Proto DataStore.
- `ResetTutorialsUseCase()` clears all stored progress (useful for a debug/settings reset option).
- **Re-showing after a major redesign:** bump `version` in `TutorialFlow` (e.g., `1 -> 2`). Existing users automatically see the updated tutorial once.
- **Safe persistence & centralized analytics (`TutorialFlowCoordinatorViewModel`):**
  - On final segment completion or flow skip, the coordinator guards against duplicate triggers with `isPersisting`, awaits `CompleteTutorialUseCase(flow)` (rethrowing `CancellationException`, ignoring non-cancellation persistence errors so the user can still exit), logs `AppAnalyticsEvent.TutorialCompleted(flow.key)` or `AppAnalyticsEvent.TutorialSkipped(flow.key, state.currentGlobalStep)` via `AnalyticsTracker`, and only then sets `isFlowExited = true`.

---

## 4. Adding a Tutorial Segment & Flow (5 Steps)

### Step 1: Register the flow (`:feature:tutorial:domain`)
Add an entry to `TutorialFlow` in `:feature:tutorial:domain`.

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

### Step 4: Create the dumb segment (`XxxTutorialViewModel` and `XxxTutorialScreen`)

1. **Create `XxxTutorialViewModel.kt`** containing the step enum implementing `TutorialSegmentStep`, step-count constant, `UiState`, `Intent`, and `@AssistedInject` ViewModel:

```kotlin
enum class PlayerTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialSegmentStep {
    TAP_PLAY(PlayerTutorialTarget.PLAY_BUTTON),
    OPEN_EFFECTS(PlayerTutorialTarget.EFFECTS_BUTTON),
}

val PLAYER_TUTORIAL_STEP_COUNT: Int = PlayerTutorialStep.entries.size

data class PlayerTutorialUiState(
    val currentStep: PlayerTutorialStep? = PlayerTutorialStep.TAP_PLAY,
    val sampleState: PlayerUiState = PlayerUiState(/* sample data */),
    val canGoBackToPreviousSegment: Boolean = false,
    val exit: TutorialSegmentExit? = null,
) {
    val currentStepIndex: Int?
        get() = currentStep?.ordinal

    val canGoBack: Boolean
        get() = currentStep != null && (currentStep.ordinal > 0 || canGoBackToPreviousSegment)
}

sealed interface PlayerTutorialIntent {
    data class PlayerAction(val intent: PlayerIntent) : PlayerTutorialIntent
    data object NextClicked : PlayerTutorialIntent
    data object PreviousClicked : PlayerTutorialIntent
    data object SkipClicked : PlayerTutorialIntent
}

@HiltViewModel(assistedFactory = PlayerTutorialViewModel.Factory::class)
class PlayerTutorialViewModel @AssistedInject constructor(
    @Assisted("startAtLastStep") startAtLastStep: Boolean,
    @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("startAtLastStep") startAtLastStep: Boolean,
            @Assisted("canGoBackToPreviousSegment") canGoBackToPreviousSegment: Boolean,
        ): PlayerTutorialViewModel
    }

    private val _uiState = MutableStateFlow(
        PlayerTutorialUiState(
            currentStep = if (startAtLastStep) {
                PlayerTutorialStep.entries.last()
            } else {
                PlayerTutorialStep.TAP_PLAY
            },
            canGoBackToPreviousSegment = canGoBackToPreviousSegment,
        ),
    )
    val uiState: StateFlow<PlayerTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: PlayerTutorialIntent) {
        when (intent) {
            is PlayerTutorialIntent.PlayerAction -> handlePlayerAction(intent.intent)
            PlayerTutorialIntent.NextClicked -> handleNextClicked()
            PlayerTutorialIntent.PreviousClicked -> handlePreviousClicked()
            PlayerTutorialIntent.SkipClicked -> emitExit(TutorialSegmentExit.SKIPPED)
        }
    }

    private fun handlePlayerAction(intent: PlayerIntent) {
        val currentStep = _uiState.value.currentStep ?: return
        val matchesCurrentStep = when (currentStep) {
            PlayerTutorialStep.TAP_PLAY -> intent is PlayerIntent.PlayClicked
            PlayerTutorialStep.OPEN_EFFECTS -> intent is PlayerIntent.EffectsClicked
        }
        if (matchesCurrentStep) {
            advance(currentStep)
        }
    }

    private fun handleNextClicked() {
        val currentStep = _uiState.value.currentStep ?: return
        val expectedAction = when (currentStep) {
            PlayerTutorialStep.TAP_PLAY -> PlayerIntent.PlayClicked
            PlayerTutorialStep.OPEN_EFFECTS -> PlayerIntent.EffectsClicked
        }
        handlePlayerAction(expectedAction)
    }

    private fun handlePreviousClicked() {
        if (_uiState.value.exit != null) return
        val currentStep = _uiState.value.currentStep ?: return
        when (currentStep) {
            PlayerTutorialStep.OPEN_EFFECTS -> {
                _uiState.update {
                    it.copy(
                        currentStep = PlayerTutorialStep.TAP_PLAY,
                        sampleState = it.sampleState.copy(/* restore step 0 sample state */),
                    )
                }
            }
            PlayerTutorialStep.TAP_PLAY -> {
                if (_uiState.value.canGoBackToPreviousSegment) {
                    emitExit(TutorialSegmentExit.PREVIOUS)
                }
            }
        }
    }

    private fun advance(step: PlayerTutorialStep) {
        val nextStep = when (step) {
            PlayerTutorialStep.TAP_PLAY -> PlayerTutorialStep.OPEN_EFFECTS
            PlayerTutorialStep.OPEN_EFFECTS -> null
        }
        if (nextStep == null) {
            emitExit(TutorialSegmentExit.COMPLETED)
        } else {
            _uiState.update { it.copy(currentStep = nextStep) }
        }
    }

    private fun emitExit(exit: TutorialSegmentExit) {
        if (_uiState.value.exit != null) return
        _uiState.update { it.copy(currentStep = null, exit = exit) }
    }
}
```

- **No default parameter values on `@AssistedInject` constructors:** Kotlin generates a synthetic overloaded constructor when default values are present, which causes Hilt KSP (`@HiltViewModel`) compilation to fail. Use named `@Assisted("...")` qualifiers without defaults.
- **Dual progression (`PlayerAction` + `NextClicked`) + backward sync (`PreviousClicked`):** Tapping the highlighted control updates `sampleState` and advances when it matches `currentStep`; tapping **Next** simulates that same action; tapping **Previous** steps backward locally (restoring prior `sampleState` if needed) or emits `TutorialSegmentExit.PREVIOUS` when on step `0` and `canGoBackToPreviousSegment == true`.

2. **Build `XxxTutorialScreen`** with the uniform segment signature, `LaunchedEffect` dispatchers for `uiState.exit` and `uiState.currentStepIndex`, an `internal fun XxxTutorialContent(...)`, and `toTooltipContent(...)` in the Composable file:

```kotlin
@Composable
fun PlayerTutorialScreen(
    onSegmentCompleted: () -> Unit,
    onSkipped: () -> Unit,
    modifier: Modifier = Modifier,
    progress: TutorialProgress? = null,
    isFinalSegment: Boolean = true,
    canGoBackToPreviousSegment: Boolean = false,
    startAtLastStep: Boolean = false,
    onPreviousSegment: () -> Unit = {},
    onStepChanged: (Int) -> Unit = {},
    viewModel: PlayerTutorialViewModel = hiltViewModel<
        PlayerTutorialViewModel,
        PlayerTutorialViewModel.Factory,
        >(
        creationCallback = { factory ->
            factory.create(
                startAtLastStep = startAtLastStep,
                canGoBackToPreviousSegment = canGoBackToPreviousSegment,
            )
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnSegmentCompleted by rememberUpdatedState(onSegmentCompleted)
    val currentOnSkipped by rememberUpdatedState(onSkipped)
    val currentOnPreviousSegment by rememberUpdatedState(onPreviousSegment)
    val currentOnStepChanged by rememberUpdatedState(onStepChanged)

    LaunchedEffect(uiState.exit) {
        when (uiState.exit) {
            TutorialSegmentExit.COMPLETED -> currentOnSegmentCompleted()
            TutorialSegmentExit.SKIPPED -> currentOnSkipped()
            TutorialSegmentExit.PREVIOUS -> currentOnPreviousSegment()
            null -> Unit
        }
    }

    LaunchedEffect(uiState.currentStepIndex) {
        uiState.currentStepIndex?.let { stepIndex ->
            currentOnStepChanged(stepIndex)
        }
    }

    PlayerTutorialContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        progress = progress,
        isFinalSegment = isFinalSegment,
    )
}
```

- Inside `PlayerTutorialContent`: pass `onPreviousClick = if (uiState.canGoBack) { { onIntent(PlayerTutorialIntent.PreviousClicked) } } else null` to `TutorialOverlay`.
- Inside `toTooltipContent(isFinalSegment, progress, canGoBack)`: set `val previousLabel = if (canGoBack) "Previous" else null` (use `"Previous"`, **not** `"Back"`, to avoid clashing with an on-screen Back button), pass `progress = progress`, and set `nextLabel = if (isFinalSegment) "Done" else "Next"` on the segment's final step.

### Step 5: Wire nested tutorial graph & coordinator in `:app`
Reference implementation: `AppearanceTutorialGraph` across `app/.../ui/navigation/Destination.kt`, `app/.../ui/navigation/NavigationAnalytics.kt`, `app/.../ui/navigation/graphs/SettingsGraph.kt`, `app/.../ui/navigation/graphs/tutorial/AppearanceTutorialGraph.kt`, and `app/.../ui/tutorial/TutorialSegmentHost.kt`.

1. **Declare the nested graph & segment routes** in `app/.../ui/navigation/Destination.kt` (e.g., `Destination.SettingsGraph.AppearanceTutorialGraph` containing `SettingsStep` and `HomeStep`) and map every segment route in `app/.../ui/navigation/NavigationAnalytics.kt` (`toAnalyticsScreenName()`).
2. **Create `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt`** with a `TutorialFlowGraphConfig` and a `NavGraphBuilder` extension using fade-only route transitions (`tween(150)`) and `TutorialSegmentHost`:

```kotlin
private val AppearanceTutorialConfig = TutorialFlowGraphConfig(
    flow = TutorialFlow.SETTINGS_APPEARANCE,
    graphRoute = Destination.SettingsGraph.AppearanceTutorialGraph,
    segmentRoutes = listOf(
        Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
        Destination.SettingsGraph.AppearanceTutorialGraph.HomeStep,
    ),
    segmentStepCounts = listOf(
        SETTINGS_TUTORIAL_STEP_COUNT,
        HOME_OPEN_SETTINGS_TUTORIAL_STEP_COUNT,
    ),
)

internal fun NavGraphBuilder.appearanceTutorialGraph(
    navController: NavHostController,
) {
    navigation<Destination.SettingsGraph.AppearanceTutorialGraph>(
        startDestination = Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep,
        enterTransition = { fadeIn(animationSpec = tween(150)) },
        exitTransition = { fadeOut(animationSpec = tween(150)) },
        popEnterTransition = { fadeIn(animationSpec = tween(150)) },
        popExitTransition = { fadeOut(animationSpec = tween(150)) },
    ) {
        composable<Destination.SettingsGraph.AppearanceTutorialGraph.SettingsStep> { backStackEntry ->
            TutorialSegmentHost(
                navController = navController,
                backStackEntry = backStackEntry,
                config = AppearanceTutorialConfig,
                segmentIndex = 0,
            ) { bindings ->
                SettingsTutorialScreen(
                    onSegmentCompleted = bindings.onSegmentCompleted,
                    onSkipped = bindings.onSkipped,
                    progress = bindings.progress,
                    isFinalSegment = bindings.isFinalSegment,
                    canGoBackToPreviousSegment = bindings.canGoBackToPreviousSegment,
                    startAtLastStep = bindings.startAtLastStep,
                    onPreviousSegment = bindings.onPreviousSegment,
                    onStepChanged = bindings.onStepChanged,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // Register remaining segments with incrementing segmentIndex...
    }
}
```

3. **What `TutorialSegmentHost` handles for every segment:**
   - Scopes `TutorialFlowCoordinatorViewModel` to `navController.getBackStackEntry(config.graphRoute)`.
   - Uses `resolveTutorialSegmentNavigation` to navigate between segments on `activeSegmentIndex` changes (`popUpTo(currentRoute) { inclusive = true }`, `launchSingleTop = true`) and call `navController.popBackStack(route = config.graphRoute, inclusive = true)` only once `isFlowExited == true`.
   - Computes `TutorialSegmentBindings` with `isFinalSegment` and `canGoBackToPreviousSegment` derived from `segmentIndex` (preventing label flicker during exit fade animations) and forwards `onSegmentCompleted`, `onSkipped`, `onPreviousSegment`, and `onStepChanged` to `TutorialFlowIntent`.
4. **Attach the tutorial graph to its parent feature graph** in `app/.../ui/navigation/graphs/<Feature>Graph.kt` (e.g., calling `appearanceTutorialGraph(navController = navController)` inside `settingsGraph`).
5. **Auto-launch first-time users** by observing `ObserveTutorialCompletedUseCase(TutorialFlow.XXX)` at the entry screen and navigating to `Destination.<Feature>Graph.<Flow>TutorialGraph`.

---

## 5. Conventions & Gotchas

- **One target key per component, even across multiple flows:** `TutorialTargetKey` identifies a UI element on the screen, not a flow. Attach `.tutorialTarget(key)` once; multiple tutorial segments can point to the same key independently.
- **Multi-screen tutorials:**
  - *Within the same feature:* keep a single sandbox screen and switch between stateless `XxxContent` composables inside `Box` using `AnimatedContent` with a fade-only `transitionSpec` (`fadeIn(tween(150)) togetherWith fadeOut(tween(150))` — avoid default `scaleIn` + delay so `boundsInWindow()` stays accurate) so `TutorialOverlay` stays mounted without flicker.
  - *Across different features (single logical flow):*
    - Keep **one** `TutorialFlow` in `:feature:tutorial:domain` (do not add an extra auto-launched flow on secondary features).
    - Name each secondary feature's segment by its **own capability**, rather than by the calling flow (e.g., `home.ui.tutorial.opensettings.HomeOpenSettingsTutorialScreen`, not a flow-coupled `tutorial/appearance/` package), reusing that screen's shared `XxxTutorialTarget` enum.
    - Keep secondary `:feature:*:ui` modules free of `:feature:tutorial:domain`; segments depend only on `:core:ui` (and `:core:domain` via `api`).
    - Wire all segments inside `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` using `TutorialSegmentHost` and a graph-scoped `TutorialFlowCoordinatorViewModel`, with fade-only route transitions (`tween(150)`).
    - Keep `TutorialOverlay` local to each segment screen rather than lifting a global overlay above `NavHost` in `:app`.
- **Keep tooltip copy in UI, not ViewModel:** `toTooltipContent()` lives in the Composable file so strings stay localizable via `stringResource` and ViewModels stay free of `SpotlightShape` / `Dp`.
- **Use `"Previous"`, not `"Back"`, for tooltip back navigation:** Avoids label collisions in UI and Compose tests with screens that also render a `"Back"` button (such as `SettingsTutorialStep.TAP_BACK`).
- **No defaults on `@AssistedInject` constructors:** Omit Kotlin default parameter values (`= false`) on `@AssistedInject constructor(...)` parameters in `@HiltViewModel` classes so Hilt KSP does not see a synthetic overloaded constructor.
- **Centralized analytics:** Tutorial completion (`tutorial_completed`) and skip (`tutorial_skipped` with 1-based global `step_index`) are emitted by `TutorialFlowCoordinatorViewModel` in `:app`, never inside individual segments.
- **Circle vs RoundedRect cutouts:** Set `cutoutShape = SpotlightShape.Circle` on `TutorialTooltipContent` for circular buttons; `TutorialOverlay` morphs the corner radius smoothly between steps.
- **Back button:** `TutorialOverlay` installs a `BackHandler` wired to `onDismissClick`.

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
./gradlew :app:compileDebugAndroidTestKotlin :core:ui:compileDebugAndroidTestKotlin :feature:settings:ui:compileDebugAndroidTestKotlin :feature:home:ui:compileDebugAndroidTestKotlin
./gradlew :core:ui:connectedDebugAndroidTest   # requires an emulator or device
```
