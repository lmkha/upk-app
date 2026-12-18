# Hướng dẫn tự triển khai Dynamic App Icon (Theo mùa lễ)

- **Trạng thái:** Đang triển khai
- **Nhánh làm việc:** `feat/dynamic-app-icon`
- **Cơ chế:** Firebase Remote Config + `<activity-alias>` + `ProcessLifecycleOwner` (chuyển icon khi app vào nền `ON_STOP`)
- **Các bộ icon ban đầu:** `default`, `christmas`, `new_year_goat` (Việt Nam), `new_year_sheep` (quốc gia khác) — dùng adaptive vector placeholder hoặc asset thật import qua Image Asset Studio

> **Cách dùng tài liệu này:** Đây là tài liệu tự học và tự làm dành cho bạn. Mỗi Phase đều giải thích **tại sao phải thiết kế như vậy**, kèm **code khung gợi ý**, **checklist tự đánh dấu (`- [ ]`)** và **lệnh kiểm tra** để bạn tự tin hoàn thành từng phần.

---

## Phần 1: Hiểu bản chất trước khi code (Mental Model)

### 1.1. Tại sao không tải ảnh từ server về làm app icon được?
Trên Android, màn hình chính (Launcher) không chạy code của app để vẽ icon — nó đọc metadata tĩnh từ file `AndroidManifest.xml` thông qua `PackageManager`. Vì lý do bảo mật và hiệu năng, hệ điều hành không cho phép tải một file PNG/WebP từ mạng về rồi gắn trực tiếp làm app icon.

Vì vậy, mọi bộ icon muốn hiển thị (Default, Noel, Năm mới Dê, Năm mới Cừu) **đều phải được đóng gói sẵn trong APK/AAB**. Điều chúng ta thay đổi lúc chạy app là **bật/tắt cổng vào nào đang đại diện cho app**.

### 1.2. `<activity-alias>` hoạt động ra sao?
Bình thường, `MainActivity` giữ `<intent-filter>` với `MAIN` + `LAUNCHER`. Khi làm Dynamic App Icon:
1. Ta **gỡ** `MAIN` / `LAUNCHER` ra khỏi `MainActivity` thật.
2. Ta khai báo 4 `<activity-alias>` giả cùng trỏ `android:targetActivity="com.example.upk.MainActivity"`:
   - `com.example.upk.MainActivityDefault` (`enabled="true"`, mang icon mặc định)
   - `com.example.upk.MainActivityChristmas` (`enabled="false"`, mang icon Noel)
   - `com.example.upk.MainActivityNewYearGoat` (`enabled="false"`, mang icon Năm mới Dê — cho Việt Nam)
   - `com.example.upk.MainActivityNewYearSheep` (`enabled="false"`, mang icon Năm mới Cừu — cho các nước khác)
3. Khi người dùng bấm vào bất kỳ alias nào đang bật, Android đều mở cùng một `MainActivity` thật. Tại mọi thời điểm, chỉ có **đúng 1 alias** được bật.

### 1.3. Kiến trúc chuẩn Clean Architecture trong UPK (từng module thuộc layer nào?)

Để đạt mức **chuẩn Clean Architecture** khớp 100% với cấu trúc hiện tại của dự án (như `feature/tutorial/` chỉ gồm `domain` + `data`), ta tách rõ trách nhiệm của từng module:

| Module | Layer | Vai trò |
| --- | --- | --- |
| `:core:remoteconfig` | Data / Infrastructure | Bọc `FirebaseRemoteConfig` dưới dạng **key-value thuần generic** (`RemoteConfigProvider`). **Không chứa bất kỳ key nghiệp vụ nào** như `"app_icon_variant"` — để module này dùng chung được cho mọi feature sau này. |
| `:feature:appicon:domain` | Domain (thuần Kotlin) | Chứa `AppIconVariant`, `AppIconConfigRepository`, `AppIconSwitcher` và `GetDesiredAppIconUseCase`. Hoàn toàn không biết Firebase hay `PackageManager` là gì. |
| `:feature:appicon:data` | Data | Chứa `RemoteConfigAppIconConfigRepository` (sở hữu key `"app_icon_variant"`), depend `:core:remoteconfig` + `:feature:appicon:domain` để đọc chuỗi raw từ Remote Config và map sang `AppIconVariant`. |
| `:core:analytics` & `:core:crashlytics` | Observability | Ghi nhận sự kiện đổi icon (`app_icon_changed`) và lỗi non-fatal nếu hệ thống gặp trục trặc. |
| `:app` | Platform / Entry point | Sở hữu `AndroidManifest.xml`, các resource icon, `PackageManagerAppIconSwitcher` (implement `AppIconSwitcher` vì chỉ `:app` mới biết `MainActivity` & các alias), `AppIconSyncCoordinator` gắn với `ProcessLifecycleOwner`, và đăng ký trong `UPKApplication`. |

> **Quy tắc vàng:** Chỉ tầng **Data** (`:feature:appicon:data`) mới được phép phụ thuộc `:core:remoteconfig`. Các tầng Domain, UI hay `:app` đều không đọc trực tiếp `RemoteConfigProvider` cho nghiệp vụ App Icon.

#### Sơ đồ phụ thuộc giữa các module

```mermaid
flowchart LR
    App[":app<br/>Manifest aliases, PackageManagerAppIconSwitcher,<br/>AppIconSyncCoordinator, UPKApplication"] --> Domain[":feature:appicon:domain<br/>AppIconVariant, AppIconConfigRepository,<br/>AppIconSwitcher, GetDesiredAppIconUseCase"]
    App --> Data[":feature:appicon:data<br/>(kéo Hilt binding)"]
    App --> Analytics[":core:analytics"]
    App --> Crash[":core:crashlytics"]
    Data --> Domain
    Data --> RC[":core:remoteconfig<br/>(Generic RemoteConfigProvider + Firebase SDK)"]
    RC --> Crash
```

#### Luồng chạy thực tế (Runtime Sequence)

```mermaid
sequenceDiagram
    participant User as Người dùng
    participant Lifecycle as ProcessLifecycleOwner
    participant Coord as AppIconSyncCoordinator (:app)
    participant UseCase as GetDesiredAppIconUseCase
    participant Repo as RemoteConfigAppIconConfigRepository
    participant RC as RemoteConfigProvider (:core:remoteconfig)
    participant Switcher as PackageManagerAppIconSwitcher (:app)

    User->>Lifecycle: Mở app (ON_START)
    Lifecycle->>Coord: onStart()
    Coord->>UseCase: invoke()
    UseCase->>Repo: refreshAndGetDesiredIcon()
    Repo->>RC: fetchAndActivate() + getString("app_icon_variant")
    RC-->>Repo: "christmas"
    Repo-->>Coord: AppIconVariant.CHRISTMAS
    Note over Coord: Chỉ lưu pendingVariant = CHRISTMAS<br/>Tuyệt đối KHÔNG đổi icon khi app đang mở!

    User->>Lifecycle: Bấm Home / chuyển app (ON_STOP)
    Lifecycle->>Coord: onStop()
    Coord->>Switcher: setActiveIcon(CHRISTMAS)
    Switcher->>Switcher: 1. Bật MainActivityChristmas TRƯỚC (DONT_KILL_APP)
    Switcher->>Switcher: 2. Tắt MainActivityDefault & NewYear SAU
    Coord->>Coord: Log AppIconChanged + set Crashlytics key
```

### 1.4. 4 cái bẫy kinh điển trên Android (và cách tránh)

1. **`namespace` khác `applicationId` theo môi trường (`dev` / `staging` / `prod`):**
   - Trong `app/build.gradle.kts`, `namespace` là `com.example.upk`, nhưng `applicationId` khi cài lên máy lại là `com.example.upk.dev` hoặc `com.example.upk.staging`.
   - Do đó trong `AndroidManifest.xml`, hãy viết tên đầy đủ `android:name="com.example.upk.MainActivityDefault"` (cùng `android:targetActivity="com.example.upk.MainActivity"`).
   - Khi tạo `ComponentName` trong code Kotlin, luôn truyền `ComponentName(context.packageName, "com.example.upk.MainActivityDefault")` — **tuyệt đối không** ghép chuỗi `"${context.packageName}.MainActivityDefault"` kẻo bị tìm nhầm class `com.example.upk.dev.MainActivityDefault` không tồn tại.
2. **Thứ tự bật/tắt `PackageManager` + Idempotency:**
   - Luôn **enable alias mới TRƯỚC, rồi mới disable các alias cũ SAU** (để lỡ app bị kill giữa chừng cũng không bao giờ bị mất sạch icon).
   - Luôn truyền cờ `PackageManager.DONT_KILL_APP`.
   - Trước khi gọi `setComponentEnabledSetting`, kiểm tra trạng thái hiện tại: nếu alias đích đã bật sẵn và các alias khác đã tắt sẵn thì bỏ qua (no-op), tránh làm Launcher chớp nháy icon nhiều lần.
3. **Chỉ đổi icon khi app vào nền (`ON_STOP`):**
   - Khi một component launcher bị disable, Android/Launcher OEM có thể kill process của app ngay sau đó. Việc đợi `ON_STOP` từ `ProcessLifecycleOwner` đảm bảo người dùng không bị văng app giữa chừng.
4. **Hợp đồng đặt tên vĩnh viễn:**
   - Một khi đã release bản có `MainActivityDefault`, `MainActivityChristmas`, `MainActivityNewYearGoat`, `MainActivityNewYearSheep` lên store, **không bao giờ đổi tên hoặc xóa alias cũ** — nếu không, user đang gắn icon ngoài màn hình chính sẽ bị mất shortcut khi cập nhật app.

---

## Phần 2: Bảng theo dõi tiến độ (Progress Tracker)

| Phase | Nội dung | Trạng thái | Tiến độ | Lệnh kiểm tra |
| --- | --- | --- | --- | --- |
| Phase 0 | Tạo nhánh làm việc `feat/dynamic-app-icon` | Xong | 2/2 | `git branch --show-current` |
| Phase 1 | Hoàn thiện module `:core:remoteconfig` (Generic Data/Infra) | Đang làm | 0/7 | `./gradlew :core:remoteconfig:testDebugUnitTest` |
| Phase 2 | Tạo `:feature:appicon:domain`, `:feature:appicon:data` & Analytics event | Chưa làm | 0/8 | `./gradlew :feature:appicon:domain:testDebugUnitTest :feature:appicon:data:testDebugUnitTest :core:analytics:testDebugUnitTest` |
| Phase 3 | Chuẩn bị 3 bộ icon theo mùa & 4 `<activity-alias>` trong `:app` | Chưa làm | 0/5 | `./gradlew :app:assembleDebug lintDebug` |
| Phase 4 | Viết Switcher an toàn, `AppIconSyncCoordinator` (`ON_STOP`) & Hilt wiring | Chưa làm | 0/5 | `./gradlew :app:assembleDebug` |
| Phase 5 | Viết Unit Tests cho `:app` & chạy full PR check | Chưa làm | 0/4 | `./gradlew testDebugUnitTest lintDebug :app:assembleDebug compileDebugAndroidTestKotlin` |
| Phase 6 | Cấu hình Firebase Console, Manual QA (`adb`) & Tài liệu chính thức | Chưa làm | 0/4 | Test tay trên máy thật / emulator (`dev`, `staging`, `prod`) |

---

## Phần 3: Hướng dẫn từng bước (Phase 0 → Phase 6)

### Phase 0: Tạo nhánh làm việc

- [x] Kiểm tra trạng thái Git hiện tại.
- [x] Tạo nhánh `feat/dynamic-app-icon` tách từ `main` đúng quy ước trunk-based của UPK.

---

### Phase 1: Hoàn thiện module `:core:remoteconfig` (Generic Data/Infra)

**Mục tiêu:** Đóng gói `FirebaseRemoteConfig` thành một module hạ tầng thuần generic. Chỉ `FirebaseRemoteConfigProvider` (để `internal`) mới biết đến thư viện của Firebase; phần còn lại của app chỉ dùng interface `RemoteConfigProvider`.

> **Lưu ý sửa nhanh 3 chỗ từ template Android Studio wizard mới tạo:**
> 1. Trong `core/remoteconfig/build.gradle.kts`, sửa `namespace = "com.example.remoteconfig"` thành `"com.example.upk.core.remoteconfig"` (và dọn hoặc đổi package thư mục test từ `com/example/remoteconfig/` sang `com/example/upk/core/remoteconfig/`).
> 2. Trong `settings.gradle.kts`, chuyển dòng `include(":core:remoteconfig")` xuống ngay dưới `include(":core:crashlytics")` (tránh để trên `pluginManagement`).
> 3. Nếu không chủ định đổi JDK daemon, chạy `git checkout -- gradle/gradle-daemon-jvm.properties` để hoàn tác file bị IDE sửa tự động.

#### Bước 1.1 — Cập nhật `gradle/libs.versions.toml` và `core/remoteconfig/build.gradle.kts`

Trong `gradle/libs.versions.toml` dưới `[libraries]`, đảm bảo có cả `firebase-config` lẫn `androidx-lifecycle-process` (dùng cho Phase 4):

```toml
androidx-lifecycle-process = { group = "androidx.lifecycle", name = "lifecycle-process", version.ref = "lifecycleRuntimeKtx" }
firebase-config = { module = "com.google.firebase:firebase-config" }
```

Chỉnh `core/remoteconfig/build.gradle.kts` gọn sạch như `core/crashlytics/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.upk.android.library)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.upk.core.remoteconfig"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config)
    implementation(project(":core:crashlytics"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

#### Bước 1.2 — Tạo interface `RemoteConfigProvider` (thuần generic)

Tạo `core/remoteconfig/src/main/java/com/example/upk/core/remoteconfig/RemoteConfigProvider.kt`:

```kotlin
package com.example.upk.core.remoteconfig

interface RemoteConfigProvider {
    suspend fun fetchAndActivate(): Boolean

    fun getString(key: String, defaultValue: String = ""): String

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
}
```

*Giải thích:* Thay vì lưu `APP_ICON_VARIANT` ở đây, mỗi nơi gọi sẽ truyền thẳng `defaultValue` của riêng nó. Nhờ vậy `:core:remoteconfig` giữ được tính tái sử dụng cao nhất.

#### Bước 1.3 — Tạo `FirebaseRemoteConfigProvider` (`internal`) và `RemoteConfigModule`

Tạo `core/remoteconfig/src/main/java/com/example/upk/core/remoteconfig/firebase/FirebaseRemoteConfigProvider.kt`:

- Inject `@ApplicationContext context: Context` và `crashReporter: CrashReporter`.
- Lấy instance `FirebaseRemoteConfig.getInstance()` (hoặc `Firebase.remoteConfig`).
- Cấu hình `minimumFetchIntervalInSeconds`:
  - Kiểm tra debug build bằng `(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0`.
  - Nếu debug → `60L` giây (giúp test nhanh); nếu release → `3600L` giây (tránh bị Firebase throttle).
- Viết hàm helper `awaitTask` dùng `suspendCancellableCoroutine` để chuyển `Task<Boolean>` của Firebase thành `suspend` mà không cần thêm thư viện ngoài.
- Trong `fetchAndActivate()`, dùng `try/catch`: nếu có lỗi (trừ `CancellationException` phải ném tiếp), gọi `crashReporter.recordNonFatal(e)` và trả về `false`.
- Trong `getString(key, defaultValue)`: đọc `remoteConfig.getString(key).ifBlank { defaultValue }`.

Tạo `core/remoteconfig/src/main/java/com/example/upk/core/remoteconfig/di/RemoteConfigModule.kt`:

```kotlin
package com.example.upk.core.remoteconfig.di

import com.example.upk.core.remoteconfig.RemoteConfigProvider
import com.example.upk.core.remoteconfig.firebase.FirebaseRemoteConfigProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RemoteConfigModule {
    @Binds
    @Singleton
    abstract fun bindRemoteConfigProvider(
        implementation: FirebaseRemoteConfigProvider,
    ): RemoteConfigProvider
}
```

#### Checklist Phase 1 & Kiểm tra

- [ ] Sửa `namespace` trong `core/remoteconfig/build.gradle.kts` thành `com.example.upk.core.remoteconfig` và dọn package test mẫu.
- [ ] Dời `include(":core:remoteconfig")` xuống nhóm `core` trong `settings.gradle.kts`.
- [ ] Revert `gradle/gradle-daemon-jvm.properties` nếu không chủ ý đổi JDK daemon.
- [ ] Thêm `androidx-lifecycle-process` vào `gradle/libs.versions.toml` và cập nhật dependencies cho `core/remoteconfig/build.gradle.kts`.
- [ ] Viết `RemoteConfigProvider.kt`, `FirebaseRemoteConfigProvider.kt` và `RemoteConfigModule.kt`.
- [ ] Viết unit test kiểm tra hợp đồng/fake hoặc logic helper trong `core/remoteconfig/src/test/java/com/example/upk/core/remoteconfig/`.
- [ ] Chạy lệnh verify và có thể tạo 1 commit gọn (`feat: add core remoteconfig module`):
  ```bash
  ./gradlew :core:remoteconfig:testDebugUnitTest
  ```

---

### Phase 2: Tạo `:feature:appicon:domain`, `:feature:appicon:data` & Analytics Event

**Mục tiêu:** Tổ chức nghiệp vụ App Icon đúng chuẩn Clean Architecture (`ui -> domain <- data`), giống hệt cấu trúc `feature/tutorial/`.

#### Bước 2.1 — Tạo `:feature:appicon:domain` (thuần Kotlin)

1. Copy `feature/settings/domain/build.gradle.kts` sang `feature/appicon/domain/build.gradle.kts`, đổi `namespace = "com.example.upk.appicon.domain"`.
2. Tạo `feature/appicon/domain/src/main/AndroidManifest.xml` (thẻ `<manifest />` rỗng).
3. Tạo các file trong `feature/appicon/domain/src/main/java/com/example/upk/appicon/domain/`:
   - `model/AppIconVariant.kt`:
     ```kotlin
     enum class AppIconVariant(val remoteValue: String) {
         DEFAULT("default"),
         CHRISTMAS("christmas"),
         NEW_YEAR_GOAT("new_year_goat"),
         NEW_YEAR_SHEEP("new_year_sheep");

         companion object {
             fun fromRemoteValue(raw: String?): AppIconVariant {
                 val normalized = raw?.trim()?.lowercase() ?: return DEFAULT
                 return entries.firstOrNull { it.remoteValue == normalized } ?: DEFAULT
             }
         }
     }
     ```
   - `repository/AppIconConfigRepository.kt`:
     ```kotlin
     interface AppIconConfigRepository {
         suspend fun refreshAndGetDesiredIcon(): AppIconVariant
     }
     ```
   - `switcher/AppIconSwitcher.kt`:
     ```kotlin
     interface AppIconSwitcher {
         fun getActiveIcon(): AppIconVariant
         fun setActiveIcon(variant: AppIconVariant): Boolean
     }
     ```
   - `usecase/GetDesiredAppIconUseCase.kt` (đúng pattern `operator fun invoke` của UPK):
     ```kotlin
     class GetDesiredAppIconUseCase @Inject constructor(
         private val repository: AppIconConfigRepository,
     ) {
         suspend operator fun invoke(): AppIconVariant = repository.refreshAndGetDesiredIcon()
     }
     ```
4. Viết unit test trong `feature/appicon/domain/src/test/`:
   - `AppIconVariantTest.kt`: kiểm tra map đúng giá trị, xử lý khoảng trắng/chữ hoa, và fallback về `DEFAULT` khi `null`, rỗng hoặc lạ.
   - `GetDesiredAppIconUseCaseTest.kt`: dùng `FakeAppIconConfigRepository`.

#### Bước 2.2 — Tạo `:feature:appicon:data`

1. Tạo `feature/appicon/data/build.gradle.kts` (theo mẫu `feature/tutorial/data/build.gradle.kts` — không cần Proto DataStore nếu chỉ đọc Remote Config):
   - `namespace = "com.example.upk.appicon.data"`
   - `implementation(project(":feature:appicon:domain"))`
   - `implementation(project(":core:remoteconfig"))`
   - `hilt-android`, `ksp`, `kotlinx-coroutines-core`, `junit`, `kotlinx-coroutines-test`.
2. Tạo `RemoteConfigAppIconConfigRepository.kt`:
   ```kotlin
   private const val KEY_APP_ICON_VARIANT = "app_icon_variant"

   internal class RemoteConfigAppIconConfigRepository @Inject constructor(
       private val remoteConfigProvider: RemoteConfigProvider,
   ) : AppIconConfigRepository {
       override suspend fun refreshAndGetDesiredIcon(): AppIconVariant {
           remoteConfigProvider.fetchAndActivate()
           val raw = remoteConfigProvider.getString(
               key = KEY_APP_ICON_VARIANT,
               defaultValue = AppIconVariant.DEFAULT.remoteValue,
           )
           return AppIconVariant.fromRemoteValue(raw)
       }
   }
   ```
3. Tạo `AppIconDataModule.kt` (`@Binds @Singleton` bind `RemoteConfigAppIconConfigRepository` vào `AppIconConfigRepository`).
4. Viết `RemoteConfigAppIconConfigRepositoryTest.kt` dùng `FakeRemoteConfigProvider`.

#### Bước 2.3 — Thêm Analytics Event vào `:core:analytics`

Trong `core/analytics/src/main/java/com/example/upk/core/analytics/AppAnalyticsEvent.kt`, thêm:

```kotlin
data class AppIconChanged(
    val fromVariant: String,
    val toVariant: String,
) : AppAnalyticsEvent {
    override val name: String = "app_icon_changed"
    override val params: Map<String, Any> = mapOf(
        "from_variant" to fromVariant,
        "to_variant" to toVariant,
    )
}
```

#### Bước 2.4 — Khai báo module vào Gradle

- Thêm `include(":feature:appicon:domain")` và `include(":feature:appicon:data")` vào `settings.gradle.kts`.
- Trong `app/build.gradle.kts`, thêm:
  - `implementation(libs.androidx.lifecycle.process)`
  - `implementation(project(":feature:appicon:domain"))`
  - `implementation(project(":feature:appicon:data"))` *(chỉ để kéo Hilt binding, `:app` gọi use case từ `:domain`)*

#### Checklist Phase 2 & Kiểm tra

- [ ] Tạo `:feature:appicon:domain` (`build.gradle.kts`, `AndroidManifest.xml`, `AppIconVariant`, `AppIconConfigRepository`, `AppIconSwitcher`, `GetDesiredAppIconUseCase`).
- [ ] Viết `AppIconVariantTest` và `GetDesiredAppIconUseCaseTest`.
- [ ] Tạo `:feature:appicon:data` (`build.gradle.kts`, `AndroidManifest.xml`, `RemoteConfigAppIconConfigRepository`, `AppIconDataModule`).
- [ ] Viết `RemoteConfigAppIconConfigRepositoryTest` với `FakeRemoteConfigProvider`.
- [ ] Thêm `AppAnalyticsEvent.AppIconChanged` vào `:core:analytics`.
- [ ] Khai báo 2 module mới trong `settings.gradle.kts` và depend trong `app/build.gradle.kts`.
- [ ] Verify toàn bộ test tầng domain/data/analytics:
  ```bash
  ./gradlew :feature:appicon:domain:testDebugUnitTest :feature:appicon:data:testDebugUnitTest :core:analytics:testDebugUnitTest
  ```

---

### Phase 3: Chuẩn bị Adaptive Icon & 4 `<activity-alias>` trong `:app`

**Mục tiêu:** Chuẩn bị 3 bộ icon theo mùa (`christmas`, `new_year_goat`, `new_year_sheep`) và khai báo 4 `<activity-alias>` trong `app/src/main/AndroidManifest.xml`. Vì `MIN_SDK = 29` (`build-logic/src/main/kotlin/AndroidCommon.kt`), 100% thiết bị hỗ trợ đều dùng Adaptive Icon (`mipmap-anydpi-v26/`), không cần tạo 5 thư mục ảnh `.webp` cho mỗi mùa nếu import bằng Image Asset Studio đúng chuẩn adaptive.

#### Bước 3.1 — Chuẩn bị 3 bộ Adaptive Icon theo mùa

Tham khảo `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` hoặc import PNG bằng Android Studio Image Asset Studio (nhớ đổi **Layer Name** riêng cho từng mùa để không ghi đè `ic_launcher_foreground`/`ic_launcher_background`):

1. **Bộ Noel (`christmas`)**:
   - `app/src/main/res/drawable/ic_launcher_christmas_background.xml` (hoặc PNG/webp layer)
   - `app/src/main/res/drawable/ic_launcher_christmas_foreground.xml` (hoặc PNG/webp layer nằm trong vùng an toàn `66dp`)
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_christmas.xml`
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_christmas_round.xml`
2. **Bộ Năm mới — Dê (`new_year_goat`, dành cho Việt Nam)**:
   - `app/src/main/res/drawable/ic_launcher_new_year_goat_background.xml`
   - `app/src/main/res/drawable/ic_launcher_new_year_goat_foreground.xml`
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_new_year_goat.xml`
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_new_year_goat_round.xml`
3. **Bộ Năm mới — Cừu (`new_year_sheep`, dành cho các quốc gia khác)**:
   - `app/src/main/res/drawable/ic_launcher_new_year_sheep_background.xml`
   - `app/src/main/res/drawable/ic_launcher_new_year_sheep_foreground.xml`
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_new_year_sheep.xml`
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_new_year_sheep_round.xml`

Ví dụ `ic_launcher_christmas.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_christmas_background" />
    <foreground android:drawable="@drawable/ic_launcher_christmas_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_christmas_foreground" />
</adaptive-icon>
```

#### Bước 3.2 — Sửa `app/src/main/AndroidManifest.xml`

Gỡ `<intent-filter>` khỏi `.MainActivity` và thêm 4 `<activity-alias>` ngay bên dưới:

```xml
<activity
    android:name=".MainActivity"
    android:exported="true"
    android:configChanges="uiMode"
    android:theme="@style/Theme.AndroidSpace" />

<activity-alias
    android:name="com.example.upk.MainActivityDefault"
    android:enabled="true"
    android:exported="true"
    android:icon="@mipmap/ic_launcher"
    android:label="@string/app_name"
    android:roundIcon="@mipmap/ic_launcher_round"
    android:targetActivity="com.example.upk.MainActivity">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity-alias>

<activity-alias
    android:name="com.example.upk.MainActivityChristmas"
    android:enabled="false"
    android:exported="true"
    android:icon="@mipmap/ic_launcher_christmas"
    android:label="@string/app_name"
    android:roundIcon="@mipmap/ic_launcher_christmas_round"
    android:targetActivity="com.example.upk.MainActivity">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity-alias>

<activity-alias
    android:name="com.example.upk.MainActivityNewYearGoat"
    android:enabled="false"
    android:exported="true"
    android:icon="@mipmap/ic_launcher_new_year_goat"
    android:label="@string/app_name"
    android:roundIcon="@mipmap/ic_launcher_new_year_goat_round"
    android:targetActivity="com.example.upk.MainActivity">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity-alias>

<activity-alias
    android:name="com.example.upk.MainActivityNewYearSheep"
    android:enabled="false"
    android:exported="true"
    android:icon="@mipmap/ic_launcher_new_year_sheep"
    android:label="@string/app_name"
    android:roundIcon="@mipmap/ic_launcher_new_year_sheep_round"
    android:targetActivity="com.example.upk.MainActivity">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity-alias>
```

#### Checklist Phase 3 & Kiểm tra

- [ ] Tạo/import bộ icon `christmas`.
- [ ] Tạo/import bộ icon `new_year_goat`.
- [ ] Tạo/import bộ icon `new_year_sheep`.
- [ ] Cập nhật `app/src/main/AndroidManifest.xml` với đủ 4 `<activity-alias>`.
- [ ] Chạy build + lint và thử chạy app từ Android Studio (nếu Run Configuration báo không tìm thấy Default Activity thì chọn lại `Launch: Default Activity`):
  ```bash
  ./gradlew :app:assembleDebug lintDebug
  ```

---

### Phase 4: Viết Switcher an toàn, Lifecycle Coordinator (`ON_STOP`) & Hilt Wiring trong `:app`

**Mục tiêu:** Hiện thực `AppIconSwitcher` (bằng `PackageManager`) và bộ điều phối `AppIconSyncCoordinator` (bằng `ProcessLifecycleOwner`). Ta tách lớp gọi `PackageManager` thành một interface nhỏ `ComponentStateGateway` để ở Phase 5 viết được unit test thuần JVM mà không cần Robolectric hay thư viện mock.

#### Bước 4.1 — Tạo `ComponentStateGateway.kt`

Tạo `app/src/main/java/com/example/upk/appicon/ComponentStateGateway.kt`:

```kotlin
package com.example.upk.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface ComponentStateGateway {
    fun getComponentEnabledSetting(className: String): Int
    fun setComponentEnabled(className: String, enabled: Boolean)
}

internal class PackageManagerComponentStateGateway @Inject constructor(
    @ApplicationContext private val context: Context,
) : ComponentStateGateway {

    private val packageManager: PackageManager = context.packageManager

    override fun getComponentEnabledSetting(className: String): Int =
        packageManager.getComponentEnabledSetting(ComponentName(context.packageName, className))

    override fun setComponentEnabled(className: String, enabled: Boolean) {
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, className),
            state,
            PackageManager.DONT_KILL_APP,
        )
    }
}
```

#### Bước 4.2 — Tạo `PackageManagerAppIconSwitcher.kt`

Tạo `app/src/main/java/com/example/upk/appicon/PackageManagerAppIconSwitcher.kt` implement `AppIconSwitcher`:

1. Map `AppIconVariant` sang tên class cố định:
   - `DEFAULT` → `"com.example.upk.MainActivityDefault"`
   - `CHRISTMAS` → `"com.example.upk.MainActivityChristmas"`
   - `NEW_YEAR_GOAT` → `"com.example.upk.MainActivityNewYearGoat"`
   - `NEW_YEAR_SHEEP` → `"com.example.upk.MainActivityNewYearSheep"`
2. **Mẹo hiểu `COMPONENT_ENABLED_STATE_DEFAULT`:** Khi app vừa cài xong, Android trả về `0` (`COMPONENT_ENABLED_STATE_DEFAULT`), nghĩa là lấy giá trị `android:enabled` trong Manifest. Vì vậy hàm kiểm tra đang bật sẽ là:
   - `state == COMPONENT_ENABLED_STATE_ENABLED` → `true`
   - `state == COMPONENT_ENABLED_STATE_DEFAULT` → `variant == AppIconVariant.DEFAULT`
   - còn lại → `false`
3. Trong `setActiveIcon(variant)`:
   - Nếu `variant` đang bật sẵn **và** mọi variant khác đang tắt sẵn → trả về `false` (không ghi thừa xuống hệ thống).
   - Ngược lại: **gọi `setComponentEnabled(target, true)` TRƯỚC**, sau đó lặp qua các variant khác gọi `setComponentEnabled(other, false)`, rồi trả về `true`.

#### Bước 4.3 — Tạo `AppIconSyncCoordinator.kt`

Tạo `app/src/main/java/com/example/upk/appicon/AppIconSyncCoordinator.kt` implement `DefaultLifecycleObserver`:

- Inject: `GetDesiredAppIconUseCase`, `AppIconSwitcher`, `AnalyticsTracker`, `CrashReporter`, `@ApplicationScope CoroutineScope`.
- Giữ `@Volatile private var pendingVariant: AppIconVariant? = null`.
- `onStart(owner)`: launch coroutine trên `@ApplicationScope`, gọi `getDesiredAppIconUseCase()`, gán kết quả vào `pendingVariant` (bọc `try/catch` bảo vệ coroutine, ném lại `CancellationException`).
- `onStop(owner)`: lấy `val target = pendingVariant ?: return`. Trong `try/catch`:
  - `val previous = appIconSwitcher.getActiveIcon()`
  - `val changed = appIconSwitcher.setActiveIcon(target)`
  - Nếu `changed == true`: log `analyticsTracker.logEvent(AppAnalyticsEvent.AppIconChanged(previous.remoteValue, target.remoteValue))` và `crashReporter.setCustomKey("app_icon_variant", target.remoteValue)`.
  - Nếu có `Exception`: gọi `crashReporter.recordNonFatal(e)`.

#### Bước 4.4 — Hilt binding & gắn vào `UPKApplication`

1. Tạo `app/src/main/java/com/example/upk/di/AppIconModule.kt` (`@Binds @Singleton` cho `ComponentStateGateway` và `AppIconSwitcher`).
2. Trong `app/src/main/java/com/example/upk/UPKApplication.kt`:
   ```kotlin
   @HiltAndroidApp
   class UPKApplication : Application() {

       @Inject
       lateinit var appIconSyncCoordinator: AppIconSyncCoordinator

       override fun onCreate() {
           super.onCreate()
           ProcessLifecycleOwner.get().lifecycle.addObserver(appIconSyncCoordinator)
       }
   }
   ```

#### Checklist Phase 4 & Kiểm tra

- [ ] Tạo `ComponentStateGateway.kt`.
- [ ] Tạo `PackageManagerAppIconSwitcher.kt`.
- [ ] Tạo `AppIconSyncCoordinator.kt`.
- [ ] Tạo `AppIconModule.kt` để bind Hilt.
- [ ] Đăng ký `appIconSyncCoordinator` trong `UPKApplication.onCreate()` và chạy:
  ```bash
  ./gradlew :app:assembleDebug
  ```

---

### Phase 5: Viết Unit Tests cho `:app` & chạy full PR check

**Mục tiêu:** Theo quy ước của UPK (`.claude/rules/testing.md`), dùng **hand-written fakes** (không dùng Mockito/MockK) để chứng minh mọi ràng buộc an toàn đều hoạt động đúng.

#### Bước 5.1 — Tạo các Fake trong `app/src/test/java/com/example/upk/appicon/`

- `FakeComponentStateGateway`: lưu trạng thái bằng `MutableMap<String, Int>` và ghi lại thứ tự các lần gọi vào `val setCalls: MutableList<Pair<String, Boolean>>` (để assert được "bật trước, tắt sau").
- `FakeAppIconConfigRepository`: cấu hình sẵn giá trị trả về hoặc exception.
- `FakeAppIconSwitcher`: lưu `activeIcon`, danh sách `setCalls`, và `exceptionToThrow`.
- `FakeAnalyticsTracker` & `FakeCrashReporter`: lưu các event và non-fatal exception đã nhận.

#### Bước 5.2 — Các test case nên viết

1. **`PackageManagerAppIconSwitcherTest`:**
   - `` `getActiveIcon returns DEFAULT on fresh install state` ``
   - `` `setActiveIcon enables target alias before disabling others` `` (kiểm tra `setCalls.first() == ("com.example.upk.MainActivityChristmas" to true)` trước mọi lệnh `false`!)
   - `` `setActiveIcon returns false and performs no writes when target is already active` ``
   - `` `setActiveIcon repairs state when multiple aliases are enabled` ``
2. **`AppIconSyncCoordinatorTest`** (dùng `runTest` + `UnconfinedTestDispatcher` truyền làm `@ApplicationScope`):
   - `` `onStart fetches desired icon without switching while in foreground` ``
   - `` `onStop applies pending icon switch and logs analytics` ``
   - `` `onStop does not log analytics when icon is already active` ``
   - `` `switcher exception on stop is reported as non-fatal` ``

#### Checklist Phase 5 & Kiểm tra toàn dự án

- [ ] Tạo các fake trong `app/src/test/java/com/example/upk/appicon/`.
- [ ] Viết `PackageManagerAppIconSwitcherTest`.
- [ ] Viết `AppIconSyncCoordinatorTest`.
- [ ] Chạy đủ 4 task của CI PR check tại local:
  ```bash
  ./gradlew testDebugUnitTest lintDebug :app:assembleDebug compileDebugAndroidTestKotlin
  ```

---

### Phase 6: Cấu hình Firebase Console, Test thực tế (`adb`) & Tài liệu

#### Bước 6.1 — Tạo parameter trên Firebase Console

Trên **Firebase Console → Remote Config** của từng môi trường (`dev`, `staging`, `prod`):
1. Tạo parameter `app_icon_variant` (kiểu **String**, giá trị mặc định `"default"`).
2. Khi chạy chiến dịch Noel/Năm mới, tạo Condition theo ngày giờ (và nên kẹp thêm điều kiện `App version >= <version_bắt_đầu_có_alias>` nếu còn nhiều user ở bản cũ):
   - Ví dụ dịp Tết/Năm mới phân vùng theo quốc gia:
     - Condition **Vietnam New Year**: `Country/Region == Vietnam` (kèm ngày giờ nếu muốn) → `"new_year_goat"`
     - Condition **Global New Year**: điều kiện ngày giờ cho các nước còn lại → `"new_year_sheep"`
     - *Lưu ý:* Trong Firebase Remote Config, điều kiện đứng trên được ưu tiên trước — hãy đặt Condition `Vietnam New Year` nằm **phía trên** Condition `Global New Year`.
3. Bấm **Publish changes**.

#### Bước 6.2 — Mẹo soi trạng thái bằng `adb` khi test tay

Với môi trường `dev` (`applicationId = com.example.upk.dev`), dùng lệnh sau để xem ngay alias nào đang `enabled` / `disabled` trên máy:

```bash
adb shell dumpsys package com.example.upk.dev | grep -A 3 MainActivity
```

- [ ] Mở app `dev` khi Remote Config là `"christmas"` → lúc đang mở app icon chưa đổi → bấm Home (`ON_STOP`) → icon ngoài Launcher đổi sang Noel.
- [ ] Đổi sang `"new_year_goat"` → mở app rồi bấm Home → icon đổi sang Năm mới Dê.
- [ ] Đổi sang `"new_year_sheep"` → mở app rồi bấm Home → icon đổi sang Năm mới Cừu.
- [ ] Đổi về `"default"` → mở app rồi bấm Home → icon quay về mặc định.
- [ ] Bật chế độ máy bay (offline) ở lần mở đầu → app không crash, giữ nguyên icon mặc định.
- [ ] Kiểm tra bản release (`isShrinkResources = true`) vẫn giữ đủ resource `ic_launcher_christmas*`, `ic_launcher_new_year_goat*` và `ic_launcher_new_year_sheep*`.

#### Bước 6.3 — Tài liệu chính thức & dọn dẹp PR

- [ ] Tạo file hướng dẫn chính thức `docs/dynamic-app-icon-guide.md` (**viết bằng tiếng Anh** theo rule `AGENTS.md`).
- [ ] Cập nhật bảng module trong `AGENTS.md` (thêm `:core:remoteconfig`, `:feature:appicon:{domain,data}`, và `docs/dynamic-app-icon-guide.md`).
- [ ] Kiểm tra `git status --short` sạch sẽ (không dính `secrets.properties`, `local.properties`, `build/`) trước khi tạo PR vào `main`.

---

## Phần 4: Bảng thay asset thật khi Designer giao icon

Khi có artwork chính thức, bạn chỉ cần thay các file tương ứng dưới đây (khung Adaptive Icon kích thước `108dp x 108dp`, nội dung chính nằm gọn trong vòng tròn an toàn `66dp` ở giữa; nhớ cập nhật cả thẻ `<monochrome>` cho Android themed icon):

| Bộ icon | Lớp | File cần thay (`app/src/main/res/...`) | Ghi chú |
| --- | --- | --- | --- |
| `christmas` | Background | `drawable/ic_launcher_christmas_background.xml` | Vector hoặc layer `108dp x 108dp` |
| `christmas` | Foreground | `drawable/ic_launcher_christmas_foreground.xml` | Artwork nằm trong vùng tròn `66dp` |
| `christmas` | Adaptive XML (thường) | `mipmap-anydpi-v26/ic_launcher_christmas.xml` | Trỏ background, foreground, monochrome |
| `christmas` | Adaptive XML (tròn) | `mipmap-anydpi-v26/ic_launcher_christmas_round.xml` | Trỏ background, foreground, monochrome |
| `new_year_goat` | Background | `drawable/ic_launcher_new_year_goat_background.xml` | Vector hoặc layer `108dp x 108dp` |
| `new_year_goat` | Foreground | `drawable/ic_launcher_new_year_goat_foreground.xml` | Artwork nằm trong vùng tròn `66dp` |
| `new_year_goat` | Adaptive XML (thường) | `mipmap-anydpi-v26/ic_launcher_new_year_goat.xml` | Trỏ background, foreground, monochrome |
| `new_year_goat` | Adaptive XML (tròn) | `mipmap-anydpi-v26/ic_launcher_new_year_goat_round.xml` | Trỏ background, foreground, monochrome |
| `new_year_sheep` | Background | `drawable/ic_launcher_new_year_sheep_background.xml` | Vector hoặc layer `108dp x 108dp` |
| `new_year_sheep` | Foreground | `drawable/ic_launcher_new_year_sheep_foreground.xml` | Artwork nằm trong vùng tròn `66dp` |
| `new_year_sheep` | Adaptive XML (thường) | `mipmap-anydpi-v26/ic_launcher_new_year_sheep.xml` | Trỏ background, foreground, monochrome |
| `new_year_sheep` | Adaptive XML (tròn) | `mipmap-anydpi-v26/ic_launcher_new_year_sheep_round.xml` | Trỏ background, foreground, monochrome |

---

## Phần 5: Quy trình bật/tắt chiến dịch & Rollback khẩn cấp

### Bật icon mùa lễ
1. Đảm bảo phiên bản app đã chứa `<activity-alias>` tương ứng đã phủ tới người dùng.
2. Vào **Firebase Console → Remote Config** (test trên `dev` → `staging` trước khi bật `prod`).
3. Đổi `app_icon_variant` sang `"christmas"`, `"new_year_goat"` (Việt Nam) hoặc `"new_year_sheep"` (quốc gia khác) và Publish.
4. Theo dõi event `app_icon_changed` trên Firebase Analytics và log trên Crashlytics.

### Rollback khẩn cấp (không cần release app mới)
1. Vào **Firebase Console → Remote Config** của môi trường gặp sự cố.
2. Đổi `app_icon_variant` về `"default"` (hoặc Rollback về version Remote Config trước đó) và Publish ngay.
3. Các máy đang hoạt động sẽ nhận giá trị `"default"` ở chu kỳ fetch tiếp theo (tối đa `3600s` ở bản release) và tự khôi phục `MainActivityDefault` ở lần `ON_STOP` kế tiếp.

---

## Phần 6: Nhật ký tiến độ (Progress Log)

| Ngày | Phase | Ghi chú | Commit / PR |
| --- | --- | --- | --- |
| 2026-12-18 | Plan & Phase 0 | Viết lại tài liệu hướng dẫn tự triển khai bằng tiếng Việt theo kiến trúc chuẩn (`:core:remoteconfig` generic + `:feature:appicon:{domain,data}` + `:app`); tạo nhánh `feat/dynamic-app-icon` | — |
