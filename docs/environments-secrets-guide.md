# Environments, Secrets & Release Flow Guide

Concise developer reference for environment switching, secret injection via `BuildConfig`, release signing, and CI/CD APK builds in the UPK app.

---

## 1. Environment Matrix

UPK does **not** use Gradle `productFlavors`. Each build targets a single environment defined by `ENVIRONMENT` in the git-ignored root `secrets.properties` file:

| `ENVIRONMENT` | `applicationId` | `versionNameSuffix` | `app_name` | GitHub Environment | CI Build Task | Release Trigger |
| --- | --- | --- | --- | --- | --- | --- |
| `dev` | `com.example.upk.dev` | `-dev` | `UPK Dev` | `develop` | `:app:assembleDebug` | Manual run (`workflow_dispatch`) |
| `staging` | `com.example.upk.staging` | `-staging` | `UPK Staging` | `staging` | `:app:assembleRelease` | Tag `v*.*.*-*` (e.g. `v1.0.0-rc.1`) or manual run |
| `prod` | `com.example.upk` | *(none)* | `UPK` | `production` | `:app:assembleRelease` | Tag `v*.*.*` (e.g. `v1.0.0`) or manual run |

`app/build.gradle.kts` requires both `secrets.properties` and a valid `ENVIRONMENT` (`dev`, `staging`, or `prod`) so a build can never fall back to production values by accident.

---

## 2. How Environment Files Flow (Local vs CI)

```mermaid
flowchart LR
    subgraph Local["Developer Machine"]
        SecretsDir["secrets/&lt;env&gt;/<br/>secrets.properties + google-services.json"] --> UseEnv["scripts/use-env.sh (or .bat)"]
    end
    subgraph CI["GitHub Actions"]
        GhSecrets["GitHub Environment Secrets<br/>SECRETS_PROPERTIES + GOOGLE_SERVICES_JSON"] --> WriteEnv[".github/scripts/write-env-files.sh"]
    end
    UseEnv --> RootFiles["secrets.properties (with ENVIRONMENT=&lt;env&gt;)<br/>app/google-services.json"]
    WriteEnv --> RootFiles
    RootFiles --> GradleApp[":app (applicationId, app_name, Google Services)"]
    RootFiles --> UpkSecrets["Modules with upk.secrets -> BuildConfig"]
```

- **Local setup:** Place the owner-provided `secrets/` folder (git-ignored) at the repository root, then run:

  ```bash
  scripts/use-env.sh dev      # macOS / Linux
  scripts\use-env.bat dev     # Windows
  ```

  Sync Gradle in Android Studio after switching environments.
- **Single source of `ENVIRONMENT`:** Files inside `secrets/<env>/secrets.properties` (and GitHub's `SECRETS_PROPERTIES` secret) must **not** define `ENVIRONMENT`. Both `scripts/use-env.*` and `.github/scripts/write-env-files.sh` inject `ENVIRONMENT=<env>` at the top and fail if the key already exists.
- **`local.properties`:** Reserved for Android Studio (`sdk.dir`); never store project config or secrets there.

---

## 3. Reading Secrets in a Module (`upk.secrets`)

The `upk.secrets` convention plugin (`build-logic/src/main/kotlin/upk.secrets.gradle.kts`) applies Google's Secrets Gradle Plugin, enables `buildFeatures.buildConfig = true`, and points it at root `secrets.properties`. Every key in `secrets.properties` becomes a `BuildConfig` field in any module that applies the plugin.

### Consuming a Secret in a Module (2 Steps)

1. Apply `alias(libs.plugins.upk.secrets)` in the module's `build.gradle.kts` (example: `:core:data`):

   ```kotlin
   plugins {
       alias(libs.plugins.upk.android.library)
       alias(libs.plugins.upk.secrets)
   }
   ```

2. Read the generated field directly from that module's `BuildConfig`:

   ```kotlin
   import com.example.upk.core.data.BuildConfig

   Retrofit.Builder()
       .baseUrl(BuildConfig.API_URL)
   ```

### Adding a New Per-Environment Key

1. Add the key to `secrets/dev/secrets.properties`, `secrets/staging/secrets.properties`, and `secrets/prod/secrets.properties`.
2. Add the same key to the `SECRETS_PROPERTIES` secret in all three GitHub Environments (`develop`, `staging`, `production`).
3. Re-run `scripts/use-env.sh <env>` (or `.bat`) locally and sync Gradle.

---

## 4. Release Signing (`staging` & `prod`)

Release builds (`:app:assembleRelease`) enable R8 minification (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), and require a signing keystore kept **outside** the repository.

### Environment Variables (Never in `secrets.properties`)

| Local Env Variable | GitHub Environment Secret (`staging`, `production`) | Purpose |
| --- | --- | --- |
| `UPK_RELEASE_KEYSTORE_FILE` | `RELEASE_KEYSTORE_BASE64` (decoded to `$RUNNER_TEMP/release-keystore.jks`) | Path to `.jks` keystore |
| `UPK_RELEASE_KEYSTORE_PASSWORD` | `RELEASE_KEYSTORE_PASSWORD` | Keystore password |
| `UPK_RELEASE_KEY_ALIAS` | `RELEASE_KEY_ALIAS` | Signing key alias |
| `UPK_RELEASE_KEY_PASSWORD` | `RELEASE_KEY_PASSWORD` | Signing key password |

- **Why not `secrets.properties`?** Every key in `secrets.properties` is compiled into `BuildConfig` and shipped inside the APK.
- **No debug-key fallback:** `validateSigningRelease` in `app/build.gradle.kts` fails the build if any `UPK_RELEASE_*` variable is missing. `minifyReleaseWithR8` and `uploadCrashlyticsMappingFileRelease` both depend on `validateSigningRelease`, so unsigned release builds stop early and upload nothing.

---

## 5. CI/CD Workflows

| Workflow | Trigger | Behavior |
| --- | --- | --- |
| `.github/workflows/pr-check.yml` | PR to `main` (`opened`, `synchronize`, `reopened`, `ready_for_review`) | Runs in `develop` (`ENVIRONMENT=dev`). Skips Gradle for draft PRs or docs/config-only PRs. Runs `testDebugUnitTest lintDebug :app:assembleDebug compileDebugAndroidTestKotlin --continue`. Uploads HTML reports on failure. |
| `.github/workflows/build-apk.yml` | Push tag `v*.*.*` or manual `workflow_dispatch` | `v*.*.*-*` → `staging` (`assembleRelease`, GitHub Pre-release); `v*.*.*` → `production` (`assembleRelease`, GitHub Release); manual run → selected environment (`develop`/`staging`/`production`, uploads APK artifact). Never cancelled (`cancel-in-progress: false`). |

### Cutting a Release

```bash
# Staging pre-release
git tag -a v1.0.0-rc.1 -m "Release v1.0.0-rc.1"
git push origin v1.0.0-rc.1

# Production release
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

---

## 6. Conventions & Gotchas

- **Keep setup scripts in sync:** When adding a new per-environment file (next to `google-services.json`), update `COPIED_FILES` in both `scripts/use-env.sh` and `scripts/use-env.bat`, and update `.github/scripts/write-env-files.sh` for CI.
- **Do not pass `BuildConfig` secrets via Hilt:** Apply `upk.secrets` in the module that needs the value and read its own `BuildConfig` directly; do not hand-write `buildConfigField` lines.
- **Never commit secret artifacts:** `secrets/`, `secrets.properties`, `local.properties`, `app/google-services.json`, and `.jks` keystores must stay git-ignored.
- **Matching `google-services.json`:** `app/google-services.json` must contain an Android client matching the active `applicationId` (`com.example.upk.dev`, `com.example.upk.staging`, or `com.example.upk`).
