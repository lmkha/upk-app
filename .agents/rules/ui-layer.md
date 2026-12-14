---
trigger: glob
globs: "**/ui/src/main/**, app/src/main/java/com/example/upk/ui/**"
description: "UI layer rules for Jetpack Compose screens, ViewModels, UiState/Intent, and navigation."
---

# UI layer rules (Compose + ViewModel)

Applies to `core/ui`, every `feature/<name>/ui` module and `app/.../ui`.

## ViewModel

Reference implementation: `feature/settings/ui/.../SettingsViewModel.kt`.

- One `data class <Screen>UiState` with defaults that represent the initial state (`isLoading = true` when data must be loaded first).
- One `sealed interface <Screen>Intent`; the ViewModel exposes a single `fun onIntent(intent: <Screen>Intent)` with an exhaustive `when`.
- State lives in `private val _uiState = MutableStateFlow(UiState())` exposed as `val uiState = _uiState.asStateFlow()`. Update with `_uiState.update { it.copy(...) }`.
- Observe domain flows in `init` with `viewModelScope.launch { useCase().distinctUntilChanged().catch { ... }.collect { ... } }`.
- One-shot work: set a `isXxxInProgress` flag, `try` the use case, `catch (e: CancellationException) { throw e }`, `catch (e: Exception)` -> error message, `finally` clear the flag.
- Guard against duplicate work (`if (state.isLoading || state.isUpdating || sameValue) return@launch`).
- Error messages: `exception.message ?: "<sensible default>"`, cleared by an explicit `ErrorMessageDismissed` intent and whenever a new action starts.
- No `android.*` imports in ViewModels except `androidx.lifecycle`. No `Context`, no resources, no navigation controller.
- Annotate `@HiltViewModel` with `@Inject constructor(useCases...)`. Inject use cases, never repositories.

## Composables

- Screen entry point: `@Composable fun <Name>Screen(modifier: Modifier = Modifier, viewModel: <Name>ViewModel = hiltViewModel(), onNavigateToX: () -> Unit = {})`. Keep `viewModel = hiltViewModel()` as a default parameter.
- Collect state with `collectAsStateWithLifecycle()`.
- Always split screens that have a ViewModel into a stateful `<Name>Screen(modifier, viewModel, onNavigate...)` and a stateless `internal fun <Name>Content(uiState, onIntent, ..., modifier)`. `<Name>Screen` collects state with `collectAsStateWithLifecycle()` and wires callbacks; `<Name>Content` renders the UI and serves as the target for `@Preview` and any future tutorial sandbox.
- Navigation callbacks are plain lambdas passed in; a feature module never references `NavController` or `Destination`.
- `Modifier` is the first optional parameter and is applied once to the root element.
- Material 3 only (`androidx.compose.material3`). Colors and typography come from `MaterialTheme`; no hardcoded `Color(...)` or `sp` values outside `app/ui/theme`.
- User-visible strings: keep the current inline-literal approach for now (existing screens do this); when a string is reused or the feature is localized, move it to `strings.xml` and use `stringResource`.
- Loading state shows `CircularProgressIndicator`; disable interactive controls while an update is in progress instead of hiding them.
- Selection groups use `Modifier.selectableGroup()` + `Modifier.selectable(role = Role.RadioButton)` on the row, with `RadioButton(onClick = null)` inside, so the whole row is clickable and accessible.

## Interactive Tutorials

Full guide: `docs/tutorial-guide.md`.

- Use an isolated dumb segment (`<Name>TutorialSegment : TutorialSegmentEntry` + `<Name>TutorialScreen(modifier, viewModel)` + `@HiltViewModel class <Name>TutorialViewModel @Inject constructor(private val flowController: TutorialFlowController)`) in `:feature:<name>:ui`, reusing stateless `<Name>Content(state, onIntent)` with sample state regardless of how simple the screen's sandbox state is. Never mix `if (isTutorial)` flags into production ViewModels, and never inject `CompleteTutorialUseCase` or reference `TutorialFlow` inside a feature segment.
- Define one `internal enum class <Name>TutorialTarget : TutorialTargetKey` per screen and have each segment's step enum implement `TutorialSegmentStep` (`:core:domain`, declaring only `targetKey: TutorialTargetKey`). Pair a stable `id: TutorialSegmentId` and `stepCount` (`<Name>TutorialStep.entries.size`) directly with `Content(modifier)` inside `<Name>TutorialSegment : TutorialSegmentEntry` (`:core:ui`) rather than exporting separate `*_STEP_COUNT` constants. Attach `Modifier.tutorialTarget(key)` **after** outer `.padding(...)` so the spotlight measures the control itself (and attaches a `BringIntoViewRequester` for automatic scroll-to-target), not its margin; reuse the same key across multiple tutorial flows if they highlight the same element.
- Keep `TutorialFlowSessionManagerImpl` (`@Singleton` in `:feature:tutorial:data`, implementing `TutorialFlowSessionManager` and `TutorialFlowController`) as the single source of truth for `sessionId`, cursor position (`TutorialCursor`), phase (`Idle`, `Active`, `Exiting`, `Persisting`, `Exited`), `canGoBack`, and `isFinalStep`, anchored to the tutorial graph's back stack lifecycle by `TutorialFlowHostViewModel` in `:app`. Do **not** use `@AssistedFactory` or duplicate step-index/exit state machines inside segment ViewModels, and do **not** pass controllers through Compose or bridge ViewModels with `LaunchedEffect` / one-shot advance flags; instead, each segment ViewModel observes `flowController.observeSegment(<Name>TutorialSegment.id)` directly in `init`, switches exhaustively on sealed `TutorialSegmentSnapshot` (`Active`, `Exiting`, `Inactive`) to project `stepIndex`, `currentGlobalStep`, `totalSteps`, `canGoBack`, and `isFinalStep` into `<Name>TutorialUiState`, preserves `sampleState` on `Exiting`/`Inactive` or unchanged step (preserving off-step previews across config changes), and calls `flowController.next(...)` / `previous(...)` / `skip(...)` / `onExitAnimationFinished(...)` directly in `onIntent`. Split `<Name>TutorialScreen` into a stateful `XxxTutorialScreen(modifier, viewModel = hiltViewModel())` and stateless `internal XxxTutorialContent(uiState, onIntent, modifier)`.
- Build segment UI with `TutorialSegmentScaffold(currentStep, tooltipContent, onNextClick, onDismissClick, ...)` (`:core:ui`) inside `<Name>TutorialContent`, which wires `LocalTutorialOverlayState`, `BringIntoView`, and `TutorialOverlay`, and reads `LocalTutorialOverlayConfig` by default (never drill `settleDelayMs` or effect flags through feature screen signatures). Keep tooltip copy, `SpotlightShape`, and optional per-step overrides (`tapHintOverride`, `tooltipPlacementOverride`) in `step.toTooltipContent(...)`, use `CoreUiR.string.tutorial_action_previous` (`"Previous"`, not `"Back"`), and set `isFinalStep = uiState.isFinalStep` on the segment's final step so `:core:ui` resolves default `"Next"`/`"Done"`/`"Close"` strings and TalkBack semantics (`heading()`, `liveRegion`, `paneTitle`, progress description). Configure `TutorialBackBehavior` (`STEP_BACK_OR_DISMISS` default, or `ALWAYS_DISMISS`) and `onRequestScrollToTarget` when scrolling custom containers.
- Declare each flow as a `TutorialFlow(key, version)` constant owned by its feature (`SettingsTutorialFlows.Appearance` in `:feature:<name>:ui` when auto-launched, or inside `:app`'s `<Flow>TutorialGraph.kt` when not auto-launched) instead of registering entries in a central enum in `:feature:tutorial:domain`. Persist completion via `CompleteTutorialUseCase` / `ObserveTutorialCompletedUseCase`, and bump `version` to re-show a tutorial after a redesign. Only add `:feature:tutorial:domain` to `:feature:<name>:ui` when that feature's production screen auto-launches via `ObserveTutorialCompletedUseCase`.
- Orchestrate flows in `:app` inside `app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt` (invoked from its parent feature graph under `app/.../ui/navigation/graphs/`) using the `tutorialFlowGraph` DSL (`app/.../ui/tutorial/TutorialFlowGraphDsl.kt`) with `segment(route, entry, isEnabled, overlayConfig)`, backed by a nested `<Flow>TutorialGraph : Destination.Graph` and `Destination.Screen` segment routes in `Destination.kt` (registered in `NavigationAnalytics.kt`). Customize overlay effects (`TutorialScrimEffect`, `TutorialTooltipTransition`, `TutorialTapHintEffect`, `TutorialTooltipPlacement`, `TutorialMotionSpec`) via `TutorialOverlayConfig` on `tutorialFlowGraph` or individual `segment(...)` calls, which `TutorialSegmentHost` (`app/.../ui/tutorial/TutorialSegmentHost.kt`) resolves (including `settleDelayMs` vs `segmentHandoffSettleDelayMs`) and provides via `LocalTutorialOverlayConfig`. `tutorialFlowGraph` uses `150ms` fade for graph enter/exit and `120ms` `fadeIn` + `ExitTransition.KeepUntilTransitionsFinished` for in-flow segment handoffs; `TutorialSegmentHost` scopes `TutorialFlowHostViewModel` (starting the session on graph entry and clearing by `sessionId` on `onCleared`) to the tutorial graph back stack entry, collects `flowState`, waits for `TutorialFlowSessionManagerImpl` to complete `Exiting` -> `Active` (segment navigation) or `Exiting` -> `Persisting` -> `Exited` (awaiting `CompleteTutorialUseCase` + `TutorialCompleted`/`TutorialSkipped` analytics), and runs `popBackStack` (`inclusive = true`) only after `phase == TutorialFlowPhase.Exited` for the matching `sessionId`. Keep `TutorialOverlay` local to each segment screen (never lift a global overlay above `NavHost`).
  - *Multi-screen within one feature:* swap stateless `XxxContent` composables inside one sandbox screen with fade-only `AnimatedContent` (no `scaleIn`) so `TutorialOverlay` stays mounted.
  - *Single flow across multiple features:* keep one `TutorialFlow`, place each secondary feature's segment in its own capability-named package (`<feature>.ui.tutorial.<capability>/`, reusing that screen's shared `XxxTutorialTarget` with zero dependency on `:feature:tutorial:domain`), and wire all segments in `:app` under `ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt`. Reference: `AppearanceTutorialGraph` (`SettingsTutorialScreen` -> `HomeOpenSettingsTutorialScreen`).

## Navigation (app module)

- Keep shared infrastructure strictly separated from feature-specific and flow-specific graphs:
  - App Shell (`app/.../ui/app/App.kt`): owns `rememberNavController()`, the `AppIntent.ScreenViewed` listener, `Scaffold`, and `UpkNavHost`; do not declare `composable<...>` entries in `App.kt`.
  - Shared navigation infrastructure (`app/.../ui/navigation/`): `Destination.kt` (`@Serializable` `Destination.Graph` containers returning `null` analytics and `Destination.Screen` leaf screens such as `Destination.MainGraph.Home`), `NavigationAnalytics.kt` (exhaustive `toAnalyticsScreenName()` + `RegisteredAnalyticsScreens`, verified by `NavigationAnalyticsTest`), and `UpkNavHost.kt` (root `NavHost` assembling top-level `*Graph(...)` extensions).
  - Feature-specific graphs (`app/.../ui/navigation/graphs/<Feature>Graph.kt`): `NavGraphBuilder` extensions (`internal fun NavGraphBuilder.<feature>Graph(...)`). Pass navigation callbacks to simple feature graphs instead of `NavHostController`; pass `NavHostController` only when a graph manages internal navigation or nested sub-graphs.
  - Tutorial flow graphs (`app/.../ui/navigation/graphs/tutorial/<Flow>TutorialGraph.kt`): build with `tutorialFlowGraph` DSL reusing the shared tutorial runtime (`TutorialFlowHostViewModel`, `TutorialSegmentHost`, `TutorialFlowGraphDsl`) in `app/.../ui/tutorial/`.

## Tests

- ViewModel: unit test under `src/test` with `MainDispatcherRule` and the feature's `Fake<Feature>Repository` plus real use cases.
- Screen / Composable: do not write Compose instrumented tests under `src/androidTest`; test presentation logic in ViewModel unit tests and pure UI helpers under `src/test`, and verify UI via `@Preview` and manual runs.
