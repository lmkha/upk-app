# Interactive Tutorial (Spotlight Overlay) Guide

Concise developer reference for building interactive, step-by-step spotlight tutorials in the UPK app.

---

## 1. Architecture Overview

The tutorial system is split into three reusable layers following `ui -> domain <- data`:

```mermaid
flowchart LR
    FeatureUi[":feature:&lt;name&gt;:ui<br/>XxxContent + XxxTutorialScreen"] --> CoreUi[":core:ui<br/>Tutorial UI Kit"]
    FeatureUi --> TutDomain[":feature:tutorial:domain<br/>TutorialFlow + UseCases"]
    TutData[":feature:tutorial:data<br/>Proto DataStore + Hilt @Binds"] --> TutDomain
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:core:domain` | `com.example.upk.core.domain.tutorial` | Shared pure-Kotlin marker contract `TutorialTargetKey` (exposed via `api` by `:core:ui` and `:feature:tutorial:domain`) |
| `:core:ui` | `com.example.upk.core.ui.tutorial` | Reusable overlay UI kit (target tracking, spotlight scrim, touch blocker, tooltip, tap hint) |
| `:feature:tutorial:domain` | `com.example.upk.tutorial.domain` | `TutorialFlow`, `TutorialStep`, `TutorialRepository`, and use cases (`ObserveTutorialCompletedUseCase`, `CompleteTutorialUseCase`, `ResetTutorialsUseCase`) |
| `:feature:tutorial:data` | `com.example.upk.tutorial.data` | Proto DataStore (`tutorial_preferences.pb`) storing `map<string, int32> completed_versions`, Hilt bindings |

### Core Pattern: Isolated Sandbox Screen

Do **not** mix `if (isTutorial)` flags into production ViewModels. Instead:

1. Split the feature screen into a stateful `XxxScreen(viewModel)` and a stateless `XxxContent(uiState, onIntent)`.
2. Attach `Modifier.tutorialTarget(...)` inside `XxxContent`. When rendered normally (outside a tutorial), the modifier is a no-op.
3. Build an isolated `XxxTutorialScreen` + `XxxTutorialViewModel` in the same feature `ui` module. It reuses `XxxContent` with sample state, drives the tutorial steps, and marks completion via `CompleteTutorialUseCase`.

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
                └── TutorialTooltipCard         // M3 card auto-positioned above or below target
```

### Public API (`com.example.upk.core.ui.tutorial`)

| File | Role |
| --- | --- |
| `TutorialTargetKey.kt` (`:core:domain`) | Marker interface implemented by each feature's target enum |
| `TutorialOverlayState.kt` | Holds registered target bounds (`boundsFor`), `rememberTutorialOverlayState()`, `LocalTutorialOverlayState` (`register`/`unregister` and constructor are `internal`) |
| `TutorialTargetModifier.kt` | `Modifier.tutorialTarget(targetKey, enabled)` — reports `boundsInWindow()` and cleans up on dispose |
| `TutorialOverlay.kt` | Orchestrates scrim, touch blocker, tap hint, tooltip auto-placement, step animations, and `BackHandler` |
| `TutorialTooltipContent.kt` | UI model for a step (`title`, `description`, `nextLabel`, `touchMode`, `cutoutShape`) |
| `SpotlightShape.kt` | `SpotlightShape.RoundedRect(cornerRadius)` or `SpotlightShape.Circle` |
| `TutorialTouchMode.kt` | `PASS_THROUGH_TARGET` (user can tap the highlighted control) or `INTERCEPT_ALL` (tooltip-only step) |

### Internal Components (`internal` to `:core:ui`)

| File | Role |
| --- | --- |
| `SpotlightScrim.kt` | `Canvas` using `CompositingStrategy.Offscreen` + `BlendMode.Clear` |
| `TutorialTouchBlocker.kt` | Custom 4-rect `Layout` (Top/Bottom/Left/Right) around `targetRect` so real touches pass through the hole |
| `TapHintIndicator.kt` | Pulsing ripple at the spotlight center (no touch interception) |
| `TutorialTooltipCard.kt` | Material 3 tooltip card with title, description, close button, and action button |

---

## 3. Persistence & Versioning (`:feature:tutorial:{domain,data}`)

Each flow is declared in `TutorialFlow`:

```kotlin
enum class TutorialFlow(val key: String, val version: Int) {
    PLAYER_SANDBOX(key = "player_sandbox", version = 1),
    SOUND_EFFECTS(key = "sound_effects", version = 1),
}
```

- `ObserveTutorialCompletedUseCase(flow)` emits `true` when `storedVersion >= flow.version`.
- `CompleteTutorialUseCase(flow)` saves `flow.version` for `flow.key` in Proto DataStore.
- `ResetTutorialsUseCase()` clears all stored progress (useful for a debug/settings reset option).
- **Re-showing after a major redesign:** bump `version` in `TutorialFlow` (e.g., `1 -> 2`). Existing users automatically see the updated tutorial once.

---

## 4. Adding a Tutorial to a Feature (5 Steps)

### Step 1: Register the flow
Add an entry to `TutorialFlow` in `:feature:tutorial:domain`.

### Step 2: Define target keys in `:feature:<name>:ui`
Each screen defines its own target enum implementing `TutorialTargetKey`:

```kotlin
enum class PlayerTutorialTarget : TutorialTargetKey {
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

- **One key per component across all flows:** If a component is highlighted in multiple tutorial flows (e.g., `PLAYER_SANDBOX` and `SOUND_EFFECTS`), keep a **single** `TutorialTargetKey` on that component. Each flow's step enum links to that shared key in Step 4.

### Step 4: Create `XxxTutorialViewModel` and `XxxTutorialScreen`

1. **Create `XxxTutorialViewModel.kt`** containing the step enum (linking each step to its `TutorialTargetKey` via `targetKey`), `UiState`, `Intent`, and sandbox progression logic:

```kotlin
enum class PlayerTutorialStep(
    override val targetKey: TutorialTargetKey,
) : TutorialStep {
    TAP_PLAY(PlayerTutorialTarget.PLAY_BUTTON),
    OPEN_EFFECTS(PlayerTutorialTarget.EFFECTS_BUTTON),
    ;

    override val flow: TutorialFlow = TutorialFlow.PLAYER_SANDBOX
}

data class PlayerTutorialUiState(
    val currentStep: PlayerTutorialStep? = PlayerTutorialStep.TAP_PLAY,
    val sampleState: PlayerUiState = PlayerUiState(/* sample data */),
    val isFinished: Boolean = false,
)

sealed interface PlayerTutorialIntent {
    data class PlayerAction(val intent: PlayerIntent) : PlayerTutorialIntent
    data object NextClicked : PlayerTutorialIntent
    data object SkipClicked : PlayerTutorialIntent
}

@HiltViewModel
class PlayerTutorialViewModel @Inject constructor(
    private val completeTutorial: CompleteTutorialUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerTutorialUiState())
    val uiState: StateFlow<PlayerTutorialUiState> = _uiState.asStateFlow()

    fun onIntent(intent: PlayerTutorialIntent) {
        when (intent) {
            is PlayerTutorialIntent.PlayerAction -> handlePlayerAction(intent.intent)
            PlayerTutorialIntent.NextClicked -> handleNextClicked()
            PlayerTutorialIntent.SkipClicked -> finishAndPersist()
        }
    }

    private fun handlePlayerAction(intent: PlayerIntent) {
        val currentStep = _uiState.value.currentStep ?: return
        // Update sampleState so the sandbox UI reacts, then advance if the action matches currentStep.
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
        // Simulate the expected action so sampleState stays consistent, then advance.
        val expectedAction = when (currentStep) {
            PlayerTutorialStep.TAP_PLAY -> PlayerIntent.PlayClicked
            PlayerTutorialStep.OPEN_EFFECTS -> PlayerIntent.EffectsClicked
        }
        handlePlayerAction(expectedAction)
    }

    private fun advance(step: PlayerTutorialStep) {
        val nextStep = when (step) {
            PlayerTutorialStep.TAP_PLAY -> PlayerTutorialStep.OPEN_EFFECTS
            PlayerTutorialStep.OPEN_EFFECTS -> null
        }
        if (nextStep == null) {
            finishAndPersist()
        } else {
            _uiState.update { it.copy(currentStep = nextStep) }
        }
    }

    private fun finishAndPersist() {
        _uiState.update { it.copy(currentStep = null, isFinished = true) }
        viewModelScope.launch {
            completeTutorial(TutorialFlow.PLAYER_SANDBOX)
        }
    }
}
```

- **How steps link to keys and flows:** Each flow's step enum implements `TutorialStep` (`:feature:tutorial:domain`), enforcing at compile time that every step declares both `flow: TutorialFlow` and `targetKey: TutorialTargetKey`. Multiple flows can point their steps to the same `TutorialTargetKey` independently while keeping `XxxTutorialTarget` `internal`.
- **Dual progression (`PlayerAction` + `NextClicked`):** Tapping the highlighted control directly updates `sampleState` and advances when it matches `currentStep`; tapping **Next** on the tooltip simulates that same action so the sandbox UI stays in sync.

2. **Build `XxxTutorialScreen`** to look up `overlayState.boundsFor(step.targetKey)` and map each step to `TutorialTooltipContent` **in the UI layer** (so it can use `stringResource(...)` and `SpotlightShape` without leaking UI types into the ViewModel):

```kotlin
@Composable
fun PlayerTutorialScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerTutorialViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overlayState = rememberTutorialOverlayState()

    LaunchedEffect(uiState.isFinished) {
        if (uiState.isFinished) onFinished()
    }

    val step = uiState.currentStep
    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            PlayerContent(
                uiState = uiState.sampleState,
                onIntent = { viewModel.onIntent(PlayerTutorialIntent.PlayerAction(it)) },
            )
            TutorialOverlay(
                stepKey = step,
                targetBoundsInWindow = step?.let { overlayState.boundsFor(it.targetKey) },
                content = step?.toTooltipContent(),
                onNextClick = { viewModel.onIntent(PlayerTutorialIntent.NextClicked) },
                onDismissClick = { viewModel.onIntent(PlayerTutorialIntent.SkipClicked) },
            )
        }
    }
}
```

### Step 5: Wire navigation in `:app`
1. Group the feature's routes inside a nested graph in `Destination.kt` (e.g., `Destination.SettingsGraph.Settings` and `Destination.SettingsGraph.AppearanceTutorial` — one `@Serializable data object` per tutorial flow), and add the analytics screen name in `NavigationAnalytics.kt`.
2. Add the `navigation<Destination.<Feature>Graph>` block and `composable<Destination.<Feature>Graph.<Tutorial>>` entry in `App.kt`.
3. Observe `ObserveTutorialCompletedUseCase(TutorialFlow.XXX)` at the screen's entry point to auto-launch first-time users, then `popBackStack<Destination.<Feature>Graph.<Tutorial>>(inclusive = true)` when finished.

---

## 5. Conventions & Gotchas

- **One target key per component, even across multiple flows:** `TutorialTargetKey` identifies a UI element on the screen, not a flow. Attach `.tutorialTarget(key)` once; multiple tutorial flows can point to the same key independently.
- **Multi-screen tutorials:**
  - *Within the same feature:* keep a single sandbox screen and switch between stateless `XxxContent` composables inside `Box` using `AnimatedContent` with a fade-only `transitionSpec` (`fadeIn(tween(150)) togetherWith fadeOut(tween(150))` — avoid default `scaleIn` + delay so `boundsInWindow()` stays accurate) so `TutorialOverlay` stays mounted without flicker.
  - *Across different features (single logical flow):* keep **one** `TutorialFlow` entry (do not add an extra auto-launched flow on the secondary feature) and split the UI into dedicated per-flow tutorial screens inside each feature's `tutorial/<flow>/` subpackage while sharing the screen's single `XxxTutorialTarget` enum — zero cross-feature dependencies, no modifier slots, and no "God ViewModel" (reference: `SettingsTutorialScreen` → `home.ui.tutorial.appearance.AppearanceHomeTutorialScreen` for `TutorialFlow.SETTINGS_APPEARANCE`):
    - Place all chained routes of the flow inside the owning feature's `<Feature>Graph` in `Destination.kt` (e.g., `SettingsGraph.AppearanceTutorial` → `SettingsGraph.AppearanceHomeTutorial`).
    - Earlier screen(s) emit a continuation exit (`onContinueToX`) when their last step finishes **without** calling `CompleteTutorialUseCase`; `:app` navigates to the next tutorial screen with `popUpTo<PreviousTutorial> { inclusive = true }`. Skipping (Close/Back) on an earlier screen calls `CompleteTutorialUseCase` and invokes `onSkipped()`.
    - The final screen calls `CompleteTutorialUseCase` on both finish and skip, then pops itself inclusively to return to the originating screen with a clean back stack.
    - Keep `TutorialOverlay` local to each tutorial screen rather than lifting a global overlay above `NavHost` in `:app`.
- **Keep tooltip copy in UI, not ViewModel:** `toTooltipContent()` lives in the Composable file so strings stay localizable via `stringResource` and ViewModels stay free of `SpotlightShape` / `Dp`.
- **Circle vs RoundedRect cutouts:** Set `cutoutShape = SpotlightShape.Circle` on `TutorialTooltipContent` for circular buttons; `TutorialOverlay` morphs the corner radius smoothly between steps.
- **No-flicker transitions:** `TutorialOverlay` keeps the scrim mounted across step changes and animates the spotlight bounds, corner radius, tap hint, and tooltip offset automatically.
- **Back button:** `TutorialOverlay` installs a `BackHandler` wired to `onDismissClick`.

---

## 6. Running Tutorial Tests

```bash
./gradlew :feature:tutorial:domain:testDebugUnitTest
./gradlew :feature:tutorial:data:testDebugUnitTest
./gradlew :core:ui:compileDebugAndroidTestKotlin
./gradlew :core:ui:connectedDebugAndroidTest   # requires an emulator or device
```
