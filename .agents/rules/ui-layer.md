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

- Screen entry point: `@Composable fun <Name>Screen(modifier: Modifier = Modifier, viewModel: <Name>ViewModel = hiltViewModel(), onNavigateToX: () -> Unit = {})`. Keep `viewModel` as a parameter so tests can inject one.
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

- Use an isolated sandbox screen (`<Name>TutorialScreen` + `<Name>TutorialViewModel`) in the same `:feature:<name>:ui` module, reusing the stateless `<Name>Content(state, onIntent)` with sample state. Never mix `if (isTutorial)` flags into production ViewModels.
- Define one `internal enum class <Name>TutorialTarget : TutorialTargetKey` per screen and have every tutorial step enum implement `TutorialStep` (declaring both `flow: TutorialFlow` and `targetKey: TutorialTargetKey`). Attach `Modifier.tutorialTarget(key)` **after** outer `.padding(...)` so the spotlight measures the control itself, not its margin; reuse the same key across multiple tutorial flows if they highlight the same element.
- Keep tooltip copy (`stringResource(...)`) and `SpotlightShape` in the Composable file (`step.toTooltipContent()`), never in the ViewModel.
- Register flows in `TutorialFlow` (`:feature:tutorial:domain`), persist completion via `CompleteTutorialUseCase` / `ObserveTutorialCompletedUseCase`, and bump `version` to re-show a tutorial after a redesign.
- Group a feature's screen and tutorial routes in a nested `<Feature>Graph` in `Destination.kt` with one `@Serializable data object` per tutorial. Keep `TutorialOverlay` local to each tutorial screen (never lift a global overlay above `NavHost`).
  - *Multi-screen within one feature:* swap stateless `XxxContent` composables inside one sandbox screen with fade-only `AnimatedContent` (no `scaleIn`) so `TutorialOverlay` stays mounted.
  - *Single flow across multiple features:* keep one `TutorialFlow`, place each secondary feature's segment in its own `<feature>.ui.tutorial.<flow>/` subpackage (reusing that screen's shared `XxxTutorialTarget`), and chain all routes inside the owning `<Feature>Graph` in `:app` (`popUpTo<PrevTutorial> { inclusive = true }`). Earlier screens continue without marking completion; only the final screen (or Skip on any screen) calls `CompleteTutorialUseCase`. Reference: `SettingsTutorialScreen` → `AppearanceHomeTutorialScreen`.

## Navigation (app module)

- Destinations are `@Serializable` objects/classes in `app/.../ui/navigation/Destination.kt`; nested graphs are nested objects (`Destination.MainGraph.Home`).
- Wire screens in `app/.../ui/app/App.kt` with `composable<Destination.X> { XScreen(onNavigateToY = { navController.navigate(Destination.Y) }) }`.

## Tests

- ViewModel: unit test under `src/test` with `MainDispatcherRule` and the feature's `Fake<Feature>Repository` plus real use cases.
- Screen: Compose test under `src/androidTest` with `androidx.compose.ui.test.junit4.v2.createComposeRule`, rendering the screen with a hand-built ViewModel.
