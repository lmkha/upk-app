# Analytics & Crashlytics Guide

Concise developer reference for event tracking, automatic screen view tracking, and non-fatal crash reporting in the UPK app.

---

## 1. Architecture Overview

Firebase SDKs are isolated inside `:core:analytics` and `:core:crashlytics`. All other modules depend only on the public Kotlin interfaces (`AnalyticsTracker`, `CrashReporter`), keeping feature ViewModels and tests completely decoupled from Firebase:

```mermaid
flowchart LR
    FeatureUi[":feature:&lt;name&gt;:ui<br/>ViewModels"] --> CoreAnalytics[":core:analytics<br/>AnalyticsTracker + AnalyticsEvent"]
    App[":app<br/>App.kt + AppViewModel + NavigationAnalytics"] --> CoreAnalytics
    FeatureOrApp[":app / :feature:*"] --> CoreCrash[":core:crashlytics<br/>CrashReporter"]
    CoreAnalytics -. "internal @Binds" .-> FirebaseAnalytics["FirebaseAnalyticsTracker"]
    CoreCrash -. "internal @Binds" .-> FirebaseCrashlytics["FirebaseCrashReporter"]
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:core:analytics` | `com.example.upk.core.analytics` | `AnalyticsTracker`, `AnalyticsEvent`, `AppAnalyticsEvent`, internal `FirebaseAnalyticsTracker`, and `AnalyticsModule` Hilt binding |
| `:core:crashlytics` | `com.example.upk.core.crashlytics` | `CrashReporter`, internal `FirebaseCrashReporter`, and `CrashlyticsModule` Hilt binding |
| `:app` | `com.example.upk.ui.{app,navigation}` | Automatic Compose Navigation screen-view tracking (`NavigationAnalytics.kt`, `App.kt`, `AppViewModel.kt`) |

---

## 2. Analytics Contract (`:core:analytics`)

| File | Role |
| --- | --- |
| `AnalyticsTracker.kt` | Public contract: `logEvent(event: AnalyticsEvent)` and `logScreenView(screenName: String)` |
| `AnalyticsEvent.kt` | Interface with `val name: String` and `val params: Map<String, Any>` (defaults to `emptyMap()`) |
| `AppAnalyticsEvent.kt` | Shared app-level `sealed interface` events (e.g., `ThemeChanged`, `LogoutClicked`) |
| `FirebaseAnalyticsTracker.kt` | `internal` singleton wrapping `FirebaseAnalytics.getInstance(context)` |
| `AnalyticsModule.kt` | `internal` Hilt `@Module` binding `FirebaseAnalyticsTracker` to `AnalyticsTracker` |

### Supported Parameter Types

`FirebaseAnalyticsTracker` maps `event.params` values into Firebase `ParametersBuilder` as follows:

- `String`, `Long`, `Double`, `Bundle`, `Array<Bundle>` → passed directly.
- `Int` → converted to `Long`.
- `Float` → converted to `Double`.
- `Boolean` → converted to `String` (`"true"` / `"false"`).
- Any other type → ignored with a `Log.w` warning.

---

## 3. Automatic Screen View Tracking

Screen views are tracked centrally at the navigation host rather than inside individual Composables:

```text
NavHost (App.kt)
 └── navController.currentBackStackEntryFlow
      ├── flowWithLifecycle(lifecycle, Lifecycle.State.RESUMED)
      ├── mapNotNull { it.destination.toAnalyticsScreenName() }   // NavigationAnalytics.kt
      ├── distinctUntilChanged()
      └── onIntent(AppIntent.ScreenViewed(screenName))
           └── AppViewModel.trackScreenView(screenName)
                └── deduplicates against lastLoggedScreenName -> analyticsTracker.logScreenView(screenName)
```

Using `Lifecycle.State.RESUMED` + `distinctUntilChanged()` + `lastLoggedScreenName` in `AppViewModel` prevents duplicate `screen_view` events on configuration changes or recompositions.

---

## 4. Crash Reporting (`:core:crashlytics`)

| File | Role |
| --- | --- |
| `CrashReporter.kt` | Public contract: `recordNonFatal(exception: Throwable)`, `log(message: String)`, `setCustomKey(key: String, value: String)` |
| `FirebaseCrashReporter.kt` | `internal` singleton wrapping `FirebaseCrashlytics.getInstance()` |
| `CrashlyticsModule.kt` | `internal` Hilt `@Module` binding `FirebaseCrashReporter` to `CrashReporter` |

Release builds automatically upload Crashlytics mapping files (guarded by `validateSigningRelease` in `app/build.gradle.kts` so unsigned builds upload nothing).

---

## 5. Common Tasks

### Track a New Navigation Screen

Add a branch in `app/src/main/java/com/example/upk/ui/navigation/NavigationAnalytics.kt`:

```kotlin
internal fun NavDestination.toAnalyticsScreenName(): String? = when {
    hasRoute<Destination.MainGraph.Home>() -> "home"
    hasRoute<Destination.Settings>() -> "setting"
    hasRoute<Destination.Profile>() -> "profile"
    else -> null
}
```

### Add & Log an Analytics Event

1. Define the event (either in `AppAnalyticsEvent` for shared events, or a feature-local `sealed interface XxxAnalyticsEvent : AnalyticsEvent`):

   ```kotlin
   data class ThemeChanged(
       val theme: String,
   ) : AppAnalyticsEvent {
       override val name: String = "theme_changed"
       override val params: Map<String, Any> = mapOf(
           "theme" to theme,
       )
   }
   ```

2. Inject `AnalyticsTracker` in the ViewModel and call `logEvent(...)` after the action succeeds:

   ```kotlin
   updateThemeModeUseCase(themeMode)
   analyticsTracker.logEvent(AppAnalyticsEvent.ThemeChanged(theme = themeMode.name))
   ```

### Record a Non-Fatal Exception

Inject `CrashReporter` and log context before recording the exception:

```kotlin
crashReporter.setCustomKey("flow", "payment_binding")
crashReporter.log("Failed to create setup intent")
crashReporter.recordNonFatal(exception)
```

---

## 6. Conventions & Gotchas

- **Never import Firebase in feature modules:** Always inject `AnalyticsTracker` or `CrashReporter`. Both Firebase implementations are `internal` by design.
- **No PII in analytics or Crashlytics:** Never send emails, phone numbers, auth tokens, payment details, or raw API bodies in event parameters, custom keys, or breadcrumb logs.
- **Use snake_case for event and screen names:** Match Firebase Analytics naming conventions (e.g., `theme_changed`, `logout_clicked`, `home`, `setting`).
- **Keep `CancellationException` out of `recordNonFatal`:** Always rethrow `CancellationException` in coroutine `catch` blocks before calling `crashReporter.recordNonFatal(...)`.
- **Fake in unit tests:** Write a lightweight `FakeAnalyticsTracker` (recording logged events/screens in a `MutableList`) rather than using a mocking framework.

---

## 7. Running Tests

```bash
./gradlew :app:testDebugUnitTest
./gradlew :feature:settings:ui:testDebugUnitTest
./gradlew :core:analytics:testDebugUnitTest
./gradlew :core:crashlytics:testDebugUnitTest
```
