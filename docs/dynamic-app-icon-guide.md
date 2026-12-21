# Dynamic App Icon Guide

Concise developer reference for Remote Config-driven launcher icon switching in the UPK app.

---

## 1. Architecture Overview

Firebase Remote Config and Android `PackageManager` APIs are isolated behind interfaces so domain logic and unit tests stay pure Kotlin:

```mermaid
flowchart LR
    App[":app<br/>UPKApplication + AppIconSyncCoordinator<br/>PackageManagerAppIconSwitcher + ComponentStateGateway<br/>AppViewModel + MainActivity"] --> Domain[":feature:appicon:domain<br/>GetActiveAppIconUseCase + GetDesiredAppIconUseCase<br/>ApplyAppIconUseCase + ObserveAppIconUseCase<br/>AppIconVariant + AppIconStateRepository"]
    App --> CoreUI[":core:ui<br/>UpkBrandIcon + LocalBrandIconVariant"]
    Data[":feature:appicon:data<br/>AppIconConfigRepositoryImpl"] --> Domain
    Data --> RemoteConfig[":core:remoteconfig<br/>RemoteConfigProvider"]
    RemoteConfig -. "internal @Binds" .-> FirebaseRC["FirebaseRemoteConfigProvider<br/>FirebaseRemoteConfigClient"]
    App --> Analytics[":core:analytics<br/>AnalyticsTracker"]
    App --> Crashlytics[":core:crashlytics<br/>CrashReporter"]
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:core:remoteconfig` | `com.example.upk.core.remoteconfig` | `RemoteConfigProvider` contract, internal `RemoteConfigClient` / `FirebaseRemoteConfigClient` / `FirebaseRemoteConfigProvider`, and `RemoteConfigModule` Hilt binding |
| `:feature:appicon:domain` | `com.example.upk.appicon.domain` | `AppIconVariant`, `AppIconSwitchResult`, `AppIconConfigRepository`, `AppIconSwitcher`, `AppIconStateRepository`, `GetActiveAppIconUseCase`, `GetDesiredAppIconUseCase`, `ApplyAppIconUseCase`, `ObserveAppIconUseCase` |
| `:feature:appicon:data` | `com.example.upk.appicon.data` | `AppIconConfigRepositoryImpl` (reads `app_icon_variant` from `RemoteConfigProvider`) and `AppIconDataModule` Hilt binding |
| `:core:ui` | `com.example.upk.core.ui.brand` | `BrandIconVariant`, `LocalBrandIconVariant`, `UpkBrandIcon`, and `drawable-nodpi/ic_brand_logo_*.webp` assets |
| `:app` | `com.example.upk.appicon` / `com.example.upk.ui.app` / `com.example.upk.di` | `ComponentStateGateway` (`ComponentState`), `PackageManagerAppIconSwitcher`, `AppIconSyncCoordinator` (also implements `AppIconStateRepository`), `AppIconModule`, `AppViewModel`, `BrandIconVariantMapper`, `CompositionLocalProvider(LocalBrandIconVariant)` in `MainActivity`, `<activity-alias>` declarations, mipmap assets, and `ProcessLifecycleOwner` registration in `UPKApplication` |

---

## 2. Lifecycle Flow (`onStart` -> `onStop`)

`UPKApplication.onCreate()` registers `AppIconSyncCoordinator` on `ProcessLifecycleOwner.get().lifecycle`.

1. **Foreground (`onStart`)**:
   - Initializes `MutableStateFlow<AppIconVariant>` from `GetActiveAppIconUseCase()` on startup (falling back to `AppIconVariant.DEFAULT` and recording a non-fatal exception if `PackageManager` throws) to avoid flashing the wrong logo on cold start.
   - Cancels any prior in-flight `fetchJob`.
   - Launches a coroutine in `@ApplicationScope` to call `GetDesiredAppIconUseCase()`.
   - Stores the resolved `AppIconVariant` in `@Volatile pendingVariant` and emits it immediately via `AppIconStateRepository.observeCurrentIcon()` so in-app `UpkBrandIcon` updates right away.
   - Does **not** switch launcher icons while the app is in the foreground: toggling `<activity-alias>` via `PackageManager` can kill or dismiss the running task on many OEM launchers even when `PackageManager.DONT_KILL_APP` is passed.
2. **Background (`onStop`)**:
   - Reads `pendingVariant`; returns immediately if `null`.
   - Calls `ApplyAppIconUseCase(target)` and clears `pendingVariant = null` on success.
   - When `result.changed == true`, logs `AppAnalyticsEvent.AppIconChanged(fromVariant, toVariant)` and sets Crashlytics custom key `app_icon_variant`.
3. **Error handling**:
   - Always rethrows `CancellationException` before calling `CrashReporter.recordNonFatal`.
   - Remote Config fetch failures are recorded as non-fatal and leave the current icon unchanged.
   - Switcher exceptions on `onStop` are recorded as non-fatal and **preserve** `pendingVariant` so the next `onStop` retries the switch.

---

## 3. Manifest `<activity-alias>` Contract & Supported Variants

| Enum value | Remote value | Alias class name | Default `android:enabled` | Mipmap resources |
| --- | --- | --- | --- | --- |
| `AppIconVariant.DEFAULT` | `default` | `com.example.upk.MainActivityDefault` | `true` | `@mipmap/ic_launcher`, `@mipmap/ic_launcher_round` |
| `AppIconVariant.CHRISTMAS` | `christmas` | `com.example.upk.MainActivityChristmas` | `false` | `@mipmap/ic_launcher_christmas`, `@mipmap/ic_launcher_christmas_round` |
| `AppIconVariant.LUNAR_NEW_YEAR` | `lunar_new_year` | `com.example.upk.MainActivityLunarNewYear` | `false` | `@mipmap/ic_launcher_lunar_new_year`, `@mipmap/ic_launcher_lunar_new_year_round` |
| `AppIconVariant.LUNAR_NEW_YEAR_ALT` | `lunar_new_year_alt` | `com.example.upk.MainActivityLunarNewYearAlt` | `false` | `@mipmap/ic_launcher_lunar_new_year_alt`, `@mipmap/ic_launcher_lunar_new_year_alt_round` |

### Key Invariants

- `.MainActivity` has `android:exported="false"` and no `MAIN`/`LAUNCHER` `<intent-filter>`; all launcher entry points live on `<activity-alias>` entries pointing to `android:targetActivity="com.example.upk.MainActivity"`.
- Aliases use fully-qualified `com.example.upk.MainActivity*` names, and `PackageManagerComponentStateGateway` builds `ComponentName(context.packageName, className)` so `dev` (`com.example.upk.dev`), `staging` (`com.example.upk.staging`), and `prod` (`com.example.upk`) resolve accurately.
- `PackageManagerAppIconSwitcher` treats `ComponentState.DEFAULT` (`PackageManager.COMPONENT_ENABLED_STATE_DEFAULT`) as enabled **only** for `AppIconVariant.DEFAULT`.
- When switching, the target alias is enabled **before** any other enabled alias is disabled so the app never loses all launcher entries.
- Switching is idempotent (returns `false` with no `PackageManager` writes when only the target alias is effectively enabled) and repairs state if multiple aliases are enabled.
- Never rename or delete an already-shipped `<activity-alias>` while users may have it enabled. Roll traffic back to `default` first and wait across releases before removing it.

---

## 4. In-App Brand Icon (Compose)

Screens render the app logo through `UpkBrandIcon` from `:core:ui`, keeping feature UI modules free of any dependency on `:feature:appicon:domain`:

- **State flow**: `AppIconSyncCoordinator` implements `AppIconStateRepository` (`:feature:appicon:domain`), bound in `AppIconModule`. `AppViewModel` collects `ObserveAppIconUseCase()`, maps `AppIconVariant` to `BrandIconVariant` via `BrandIconVariantMapper`, and `MainActivity` provides `LocalBrandIconVariant` at the Compose root with `CompositionLocalProvider`.
- **Usage**: Call `UpkBrandIcon(size = 72.dp, contentDescription = "UPK App logo")`. By default it reads `LocalBrandIconVariant.current` and recomposes automatically when the variant updates.
- **Separate raster assets**: `:core:ui` stores rounded-square `192x192` WebP files under `core/ui/src/main/res/drawable-nodpi/ic_brand_logo_*.webp`. Never pass `@mipmap/ic_launcher_*` directly to Compose `painterResource()`: on Android 8+ those resolve to `<adaptive-icon>` XML in `mipmap-anydpi-v26/`, which throws `IllegalArgumentException` at runtime, and `:core:ui` does not depend on `:app`.
- **Previews & sandboxes**: Pass an explicit `variant` argument or wrap the composable in `CompositionLocalProvider(LocalBrandIconVariant provides BrandIconVariant.LUNAR_NEW_YEAR)`.

---

## 5. Remote Config & Campaign Operations

- **Parameter key**: `app_icon_variant` (`String`, **Client** template), default value `default`.
- **Minimum fetch interval** (`FirebaseRemoteConfigClient`):
  - Debuggable builds: `60` seconds.
  - Release builds: `3600` seconds.
- **Fallback behavior**: Unknown, blank, or static values resolve to `AppIconVariant.DEFAULT` via `AppIconVariant.fromRemoteValue`.
- **Condition priority (first match wins)**: Firebase evaluates conditions from top to bottom. Place regional overrides (for example, `lunar_new_year` targeting Vietnam) **above** global fallbacks (`lunar_new_year_alt`).
- **Time zones**: Use **Device time zone** for date/time windows spanning multiple regions so campaigns start and end on local dates.
- **Pause or rollback**:
  - To temporarily pause a campaign without losing its rule, open `app_icon_variant` → remove the condition via the `×` button (this detaches it from the parameter while keeping the condition in the **Conditions** tab) → **Save** → **Publish changes**.
  - To undo a bad publish immediately, restore a previous version from Remote Config **Change history**.

### Reusing Seasonal Slots Across Years

`lunar_new_year` and `lunar_new_year_alt` are fixed, reusable slots so the app does not add, rename, or delete `<activity-alias>` entries each zodiac year.

1. **After a campaign ends**: Set `app_icon_variant` back to `default` (or let the date/time condition expire) so devices return to `MainActivityDefault`.
2. **Before next year's campaign (2-4 weeks ahead)**: Update both asset locations and release `vX.Y.Z` (no Kotlin, manifest, or unit-test changes are required):
   - Overwrite launcher assets in `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_lunar_new_year*.webp` (and `*_alt*.webp` only in the 3 zodiac years where Vietnam differs from global: Cat/Rabbit, Buffalo/Ox, Goat/Sheep).
   - Copy the updated `192x192` rounded-square `app/src/main/res/mipmap-xxxhdpi/ic_launcher_lunar_new_year.webp` to `core/ui/src/main/res/drawable-nodpi/ic_brand_logo_lunar_new_year.webp` (and `*_alt.webp` when used).
3. **Gate the Remote Config condition by app build/version**: For Android conditions, select the Android **App** first and combine **`Build number >= <versionCode>`** with the campaign's `Date/Time` window (Device time zone) when targeting `lunar_new_year` or `lunar_new_year_alt`. Prefer `Build number` (`versionCode`) over `Version` (`versionName`) because `dev` and `staging` append `-dev` / `-staging` suffixes to `versionName`. Clients still on older builds (bundling the previous year's artwork) do not match the condition and remain on `default`.

---

## 6. Adding a New Seasonal Variant

Annual artwork updates reuse an existing slot (see Section 5). Use this checklist only when introducing a new permanent seasonal slot:

1. Generate Adaptive Icon `.webp` assets in `app/src/main/res/` (remove any generated `*-playstore.png` files and do not set `<monochrome>` to opaque artwork), and copy the `192x192` rounded-square `.webp` into `core/ui/src/main/res/drawable-nodpi/ic_brand_logo_<slot>.webp`.
2. Add the enum entry in `AppIconVariant` (`:feature:appicon:domain`) and update `AppIconVariantTest`.
3. Add the matching entry in `BrandIconVariant` and `UpkBrandIcon.toDrawableRes()` (`:core:ui`), and update `BrandIconVariantMapper` and `BrandIconVariantMapperTest` (`:app`).
4. Declare a new `<activity-alias>` in `app/src/main/AndroidManifest.xml` with `android:enabled="false"`, `android:exported="true"`, and `android:targetActivity="com.example.upk.MainActivity"`.
5. Add the alias constant and mapping in `PackageManagerAppIconSwitcher` and cover it in `PackageManagerAppIconSwitcherTest`.
6. Configure the matching condition and value for `app_icon_variant` on Firebase Remote Config in `dev`, `staging`, and `prod`.

---

## 7. Observability

- **Analytics**: `AppAnalyticsEvent.AppIconChanged` (`name = "app_icon_changed"`, params `from_variant`, `to_variant`), logged only when `result.changed == true`.
- **Crashlytics**: custom key `app_icon_variant` updated to the active variant on change, plus non-fatal reporting on Remote Config and switcher errors.

---

## 8. Verification & Manual QA

### Automated Checks

```bash
./gradlew :core:remoteconfig:testDebugUnitTest
./gradlew :core:ui:testDebugUnitTest
./gradlew :feature:appicon:domain:testDebugUnitTest
./gradlew :feature:appicon:data:testDebugUnitTest
./gradlew :app:testDebugUnitTest
./gradlew testDebugUnitTest lintDebug :app:assembleDebug compileDebugAndroidTestKotlin
```

### On-Device Verification

1. Launch the app (`UPK Dev`) for a few seconds so Remote Config fetches. Confirm the in-app `UpkBrandIcon` (for example on `HomeScreen`) updates right away in the foreground, then press **Home** to trigger `onStop`.
2. Verify which alias is enabled via `adb`:

   ```bash
   adb shell dumpsys package com.example.upk.dev | grep -A 3 MainActivity
   ```

3. Verify release builds (`isShrinkResources = true`) keep all alias mipmap resources (they are directly referenced in `AndroidManifest.xml`).
