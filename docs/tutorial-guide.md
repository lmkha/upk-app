# Kế hoạch & Hướng dẫn triển khai Tutorial (Spotlight Overlay)

Tài liệu thiết kế kiến trúc, kế hoạch từng giai đoạn và hướng dẫn code chi tiết hệ thống **Tutorial** (hướng dẫn tương tác theo từng bước có hiệu ứng khoét sáng spotlight) cho project UPK theo chuẩn Modern Android (Kotlin, Jetpack Compose, Hilt, Proto DataStore, Unidirectional Data Flow).

Phần giải thích bằng tiếng Việt, toàn bộ tên file, mã nguồn và tên test bằng tiếng Anh theo quy ước của repo.

---

## 1. Tổng quan & Quyết định kiến trúc

### Quy ước đặt tên thống nhất

Toàn bộ API công khai và tên module đều xoay quanh một khái niệm duy nhất là **`tutorial`**:

- **`:core:ui`**: `com.example.upk.core.ui.tutorial` — bộ UI component tái sử dụng (`TutorialTargetKey`, `TutorialOverlayState`, `LocalTutorialOverlayState`, `Modifier.tutorialTarget`, `TutorialOverlay`, `TutorialTouchBlocker`, `TutorialTooltipCard`, `TapHintIndicator`). Riêng thành phần vẽ lớp phủ mờ khoét lỗ bên trong giữ tên mô tả hiệu ứng là `SpotlightScrim`.
- **`:feature:tutorial:domain`**: `com.example.upk.tutorial.domain` — `TutorialFlow`, `TutorialRepository`, các UseCases đọc/ghi trạng thái hoàn thành (và `TutorialCoordinator` khi có flow mở rộng xuyên nhiều màn hình thật). Mỗi feature UI tự định nghĩa enum target riêng implement `TutorialTargetKey` ngay trong module của nó.
- **`:feature:tutorial:data`**: `com.example.upk.tutorial.data` — Proto DataStore lưu version đã hoàn thành của từng flow.

### Mô hình điều khiển Flow

Tránh nhét cờ `if (isTutorial)` rải rác vào logic nghiệp vụ của màn hình (ví dụ hàm `play()`, `seek()`), và tránh kiểu imperative cũ (Controller cầm reference màn hình rồi gọi method trực tiếp).

- **Mô hình mặc định (chính) — Sandbox / Demo (Stateless `XxxContent` + `TutorialXxxViewModel`):**
  - Tách màn hình thật thành `XxxScreen(viewModel)` (stateful) và `XxxContent(uiState, onIntent)` (stateless, gắn sẵn `Modifier.tutorialTarget(...)`).
  - Màn hướng dẫn `TutorialXxxScreen` tái sử dụng **100% `XxxContent`**, được điều khiển hoàn toàn bởi `TutorialXxxViewModel` với **dữ liệu mẫu cố định** (mock/sample).
  - **Ưu điểm:** `XxxViewModel` thật sạch 100% không dính một dòng code tutorial nào; không chạm backend/lịch sử thật; không bị lỗi khi tài khoản mới chưa có dữ liệu; tự chủ hoàn toàn từng bước tương tác (`play`, `seek`, mở BottomSheet mẫu...); sống sót qua xoay màn hình nhờ ViewModel.
  - Đọc/ghi trạng thái hoàn thành qua `TutorialRepository` (Proto DataStore).
- **Mô hình bổ sung (khi cần) — `TutorialCoordinator` độc lập (Event/State-driven):**
  - Chỉ dùng khi sản phẩm bắt buộc hướng dẫn trên **dữ liệu thật của user** và đi **xuyên nhiều màn hình thật** qua `NavHost` (xem Mục 4.8).
  - Dùng chung 100% UI kit `:core:ui` và `TutorialRepository`.

| Tiêu chí chọn nhanh | Sandbox / Demo (`XxxContent` + `TutorialXxxViewModel`) — **Mặc định** | `TutorialCoordinator` — **Bổ sung** |
| --- | --- | --- |
| Dữ liệu hiển thị | Dữ liệu mẫu cố định (tách ly 100%) | Dữ liệu thật của user |
| Độ sạch `XxxViewModel` thật | Tuyệt đối (0 dòng code tutorial) | Rất tốt (chỉ báo event & nghe command) |
| Phạm vi luồng | Màn hướng dẫn riêng (kể cả có BottomSheet/step phức tạp bên trong) | Xuyên nhiều màn hình thật qua `NavHost` |
| Quản lý step | `TutorialXxxViewModel` (scoped theo route tutorial) | `TutorialCoordinator` (`@Singleton`) |
| Lưu trạng thái hoàn thành | `TutorialRepository` (Proto DataStore) | `TutorialRepository` (Proto DataStore) |

---

## 2. Phân bổ Module theo kiến trúc UPK

Đảm bảo đúng chiều phụ thuộc `ui -> domain <- data`, pure Kotlin ở tầng domain và không tạo phụ thuộc chéo giữa các feature:

```mermaid
flowchart TD
    App[":app<br/>NavHost routes (XxxScreen & TutorialXxxScreen)"]
    CoreUi[":core:ui<br/>TutorialTargetKey, TutorialOverlayState, Modifier.tutorialTarget,<br/>TutorialOverlay, SpotlightScrim, TouchBlocker"]
    FeatureUi[":feature:&lt;name&gt;:ui<br/>XxxTutorialTarget : TutorialTargetKey<br/>Stateless XxxContent + TutorialXxxScreen + ViewModel"]
    TutDomain[":feature:tutorial:domain<br/>TutorialFlow, TutorialRepository, UseCases"]
    TutData[":feature:tutorial:data<br/>Proto DataStore, Serializer, RepositoryImpl, Hilt @Binds"]
    CoreAnalytics[":core:analytics<br/>Log tutorial events"]

    App --> CoreUi
    App --> TutDomain
    App --> FeatureUi
    FeatureUi --> CoreUi
    FeatureUi --> TutDomain
    FeatureUi --> CoreAnalytics
    TutData --> TutDomain
```

### Danh sách module & trách nhiệm

| Module | Package gốc | Nội dung chính |
| --- | --- | --- |
| `:core:ui` | `com.example.upk.core.ui.tutorial` | `TutorialTargetKey`, `TutorialOverlayState`, `LocalTutorialOverlayState`, `Modifier.tutorialTarget`, `TutorialOverlay`, `SpotlightScrim`, `TutorialTouchBlocker`, `TutorialTooltipCard`, `TapHintIndicator` |
| `:feature:tutorial:domain` | `com.example.upk.tutorial.domain` | `TutorialFlow`, `TutorialRepository`, UseCases (`ObserveTutorialCompletedUseCase`, `CompleteTutorialUseCase`, `ResetTutorialsUseCase`) |
| `:feature:tutorial:data` | `com.example.upk.tutorial.data` | `tutorial_preferences.proto`, `TutorialPreferencesSerializer`, `TutorialLocalDataSource`, `TutorialRepositoryImpl`, `TutorialDataModule` |
| `:feature:<name>:ui` | `com.example.upk.<name>.ui` | Tự khai báo `enum class XxxTutorialTarget : TutorialTargetKey`; tách `XxxContent(uiState, onIntent)` stateless gắn `.tutorialTarget(...)`; tạo `TutorialXxxScreen` + `TutorialXxxViewModel` |
| `:app` | `com.example.upk.ui.app` | Khai báo route `Destination.TutorialXxx` trong `Destination.kt` và `NavHost` của `App.kt` |

---

## 3. Kế hoạch triển khai (Checklist)

Cách theo dõi: `⬜` là chưa làm, `✅` là đã xong.

### Phase 1 — Persistence Domain (`:feature:tutorial:domain`)

- ✅ Khởi tạo module `:feature:tutorial:domain` và khai báo trong `settings.gradle.kts` (tham khảo skill `add-feature`).
- ✅ Định nghĩa `TutorialFlow` (kèm `key: String` và `version: Int`).
- ✅ Định nghĩa interface `TutorialRepository` (`observeCompletedVersion`, `markCompleted`, `resetFlow`, `resetAll`).
- ✅ Cài đặt UseCases: `ObserveTutorialCompletedUseCase`, `CompleteTutorialUseCase`, `ResetTutorialsUseCase`.
- ✅ Viết unit test cho các UseCases với `FakeTutorialRepository`.

### Phase 2 — Persistence với Proto DataStore (`:feature:tutorial:data`)

- ✅ Khởi tạo module `:feature:tutorial:data`, áp dụng plugin `upk.protobuf`.
- ✅ Tạo `src/main/proto/tutorial_preferences.proto` lưu `map<string, int32> completed_versions = 1;`.
- ✅ Viết `TutorialPreferencesSerializer`, `TutorialLocalDataSource` / `Impl`, `TutorialRepositoryImpl`.
- ✅ Bind `TutorialRepository` và provide `DataStore<TutorialPreferences>` trong `TutorialDataModule`.
- ✅ Viết unit test cho Serializer, LocalDataSource và Repository với `FakeDataStore`.

### Phase 3 — Tutorial UI Kit (`:core:ui`)

- ✅ Tạo `TutorialTargetKey`, `TutorialOverlayState`, `LocalTutorialOverlayState` và `@Composable fun Modifier.tutorialTarget(targetKey: TutorialTargetKey, enabled: Boolean = true)`.
- ✅ Tạo `SpotlightScrim` dùng `Canvas` + `CompositingStrategy.Offscreen` + `BlendMode.Clear` + `animateRectAsState`.
- ✅ Tạo `TutorialTouchBlocker` hỗ trợ 2 chế độ:
  - `PASS_THROUGH_TARGET`: dựng 4 vùng chắn Top/Bottom/Left/Right để user chạm thật vào nút bên dưới.
  - `INTERCEPT_ALL`: chặn toàn bộ, chỉ tương tác qua thẻ tooltip.
- ✅ Tạo `TapHintIndicator` (vòng tròn ripple với `rememberInfiniteTransition`).
- ✅ Tạo `TutorialTooltipCard` tự đặt phía trên hoặc phía dưới target, tránh tràn mép màn hình và system bars.
- ✅ Tạo `TutorialOverlay` tích hợp cơ chế **settle check** (đợi `Rect` ổn định sau animation chuyển màn hình/sheet rồi mới vẽ + gọi `onDisplayed`), `BackHandler` và Accessibility semantics.
- ✅ Viết Compose UI test trong `:core:ui` (`createComposeRule`) cho overlay, touch blocking và nút `Tiếp theo` / `X`.

### Phase 4 — Tích hợp màn Sandbox / Demo (Mô hình mặc định)

- ⬜ Tách màn hình nguồn thành 2 lớp: `XxxScreen(viewModel)` (stateful) và `XxxContent(uiState, onIntent)` (stateless, gắn sẵn `.tutorialTarget(...)`).
- ⬜ Định nghĩa `XxxSandboxStep`, `TutorialXxxUiState`, `TutorialXxxIntent` và `TutorialXxxViewModel` (nạp dữ liệu mẫu cố định, xử lý `XxxIntent` để cập nhật state mẫu + chuyển bước, gọi `CompleteTutorialUseCase` khi hoàn thành hoặc skip).
- ⬜ Tạo `TutorialXxxScreen` tái sử dụng 100% `XxxContent` + `rememberTutorialOverlayState()` + `TutorialOverlay`.
- ⬜ Khai báo route `Destination.TutorialXxx` trong `Destination.kt` và `App.kt`; thêm điều kiện kiểm tra lần đầu để mở màn tutorial rồi chuyển sang màn thật khi xong.
- ⬜ Viết unit test cho `TutorialXxxViewModel` (`MainDispatcherRule` + `FakeTutorialRepository`) và Compose UI test cho `TutorialXxxScreen`.

### Phase 5 — Analytics, Công cụ QA & Kiểm thử tổng thể

- ⬜ Log sự kiện qua `:core:analytics`: `tutorial_started`, `tutorial_step_viewed`, `tutorial_completed`, `tutorial_skipped`.
- ⬜ Thêm nút "Reset tutorials" trong màn hình Debug (chỉ bật ở `BuildConfig.DEBUG`) để QA test lại nhanh không cần xoá dữ liệu app.
- ⬜ Chạy kiểm thử toàn bộ:
  - `./gradlew testDebugUnitTest`
  - `./gradlew lintDebug`
  - `./gradlew compileDebugAndroidTestKotlin`
  - `./gradlew :app:assembleDebug`
- ⬜ Kiểm tra thủ công theo danh sách Edge Cases ở Phần 6.

### Phase mở rộng (chỉ làm khi có flow xuyên nhiều màn hình trên dữ liệu thật)

- ⬜ Thêm `TutorialCoordinator`, `TutorialStep`, `TutorialAction`, `TutorialCommand` trong `:feature:tutorial:domain` và unit test tương ứng (xem Mục 4.8.3).
- ⬜ Gắn `LocalTutorialOverlayState` + `TutorialOverlay` ở root `App.kt` và đồng bộ `onScreenChanged(screenName)` từ `navController.currentBackStackEntryFlow`.

---

## 4. Hướng dẫn thực hiện chi tiết

### 4.1. Marker contract (`:core:ui`)

```kotlin
// core/ui/src/main/java/com/example/upk/core/ui/tutorial/TutorialTargetKey.kt
package com.example.upk.core.ui.tutorial

interface TutorialTargetKey
```

### 4.2. Proto DataStore schema (`:feature:tutorial:data`)

Lưu theo dạng `map<string, int32>` (tên flow -> version đã hoàn thành) thay vì nhiều trường `bool` rời rạc:

- Thêm flow tutorial mới **không cần sửa file `.proto`**.
- Sau này thiết kế lại tính năng và muốn hiện lại hướng dẫn cho user cũ, chỉ cần tăng `version` từ `1` lên `2` trong `TutorialFlow`.

```protobuf
// feature/tutorial/data/src/main/proto/tutorial_preferences.proto
syntax = "proto3";

option java_package = "com.example.upk.tutorial.data";
option java_multiple_files = true;

message TutorialPreferences {
  map<string, int32> completed_versions = 1;
}
```

> Cài đặt Serializer, `TutorialLocalDataSource`, `TutorialRepositoryImpl` và `TutorialDataModule` theo khuôn mẫu sẵn có trong `feature/settings/data/` (`AppSettingsPreferencesSerializer`, `SettingsLocalDataSourceImpl`, `SettingsRepositoryImpl`, `SettingsDataModule`).

---

### 4.3. Domain Models, Repository & UseCases (`:feature:tutorial:domain`)

```kotlin
// feature/tutorial/domain/src/main/java/com/example/upk/tutorial/domain/models/TutorialFlow.kt
package com.example.upk.tutorial.domain.models

enum class TutorialFlow(
    val key: String,
    val version: Int,
) {
    PLAYER_SANDBOX(
        key = "player_sandbox",
        version = 1,
    ),
    SOUND_EFFECTS(
        key = "sound_effects",
        version = 1,
    ),
}
```

```kotlin
// feature/tutorial/domain/src/main/java/com/example/upk/tutorial/domain/repository/TutorialRepository.kt
package com.example.upk.tutorial.domain.repository

import kotlinx.coroutines.flow.Flow

interface TutorialRepository {
    fun observeCompletedVersion(flowKey: String): Flow<Int>
    suspend fun markCompleted(flowKey: String, version: Int)
    suspend fun resetFlow(flowKey: String)
    suspend fun resetAll()
}
```

```kotlin
// feature/tutorial/domain/src/main/java/com/example/upk/tutorial/domain/usecases/ObserveTutorialCompletedUseCase.kt
package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.repository.TutorialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ObserveTutorialCompletedUseCase @Inject constructor(
    private val repository: TutorialRepository,
) {
    operator fun invoke(flow: TutorialFlow): Flow<Boolean> =
        repository.observeCompletedVersion(flow.key).map { version -> version >= flow.version }
}
```

```kotlin
// feature/tutorial/domain/src/main/java/com/example/upk/tutorial/domain/usecases/CompleteTutorialUseCase.kt
package com.example.upk.tutorial.domain.usecases

import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.repository.TutorialRepository
import javax.inject.Inject

class CompleteTutorialUseCase @Inject constructor(
    private val repository: TutorialRepository,
) {
    suspend operator fun invoke(flow: TutorialFlow) {
        repository.markCompleted(flow.key, flow.version)
    }
}
```

---

### 4.4. `TutorialOverlayState` & `Modifier.tutorialTarget` (`:core:ui`)

```kotlin
// core/ui/src/main/java/com/example/upk/core/ui/tutorial/TutorialOverlayState.kt
package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

@Stable
class TutorialOverlayState {
    private val _targets = mutableStateMapOf<TutorialTargetKey, Rect>()
    val targets: Map<TutorialTargetKey, Rect> get() = _targets

    fun register(targetKey: TutorialTargetKey, boundsInWindow: Rect) {
        if (boundsInWindow.width > 0f && boundsInWindow.height > 0f) {
            _targets[targetKey] = boundsInWindow
        }
    }

    fun unregister(targetKey: TutorialTargetKey) {
        _targets.remove(targetKey)
    }

    fun boundsFor(targetKey: TutorialTargetKey): Rect? = _targets[targetKey]
}

@Composable
fun rememberTutorialOverlayState(): TutorialOverlayState = remember { TutorialOverlayState() }

val LocalTutorialOverlayState = staticCompositionLocalOf<TutorialOverlayState?> { null }

@Composable
fun Modifier.tutorialTarget(
    targetKey: TutorialTargetKey,
    enabled: Boolean = true,
): Modifier {
    val state = LocalTutorialOverlayState.current ?: return this
    if (!enabled) return this

    DisposableEffect(state, targetKey) {
        onDispose { state.unregister(targetKey) }
    }

    return this.onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            state.register(targetKey, coordinates.boundsInWindow())
        }
    }
}
```

> **Lưu ý hiệu năng:** khi `XxxContent` chạy trên màn hình thật (không bọc `LocalTutorialOverlayState`), `LocalTutorialOverlayState.current` là `null` nên `Modifier.tutorialTarget(...)` trả về `this` ngay lập tức — **0 chi phí runtime** cho màn hình thật.

---

### 4.5. `SpotlightScrim` & `TutorialTouchBlocker` (`:core:ui`)

#### Vẽ lớp phủ mờ khoét lỗ (`SpotlightScrim`)

```kotlin
// core/ui/src/main/java/com/example/upk/core/ui/tutorial/SpotlightScrim.kt
package com.example.upk.core.ui.tutorial

import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun SpotlightScrim(
    targetRect: Rect,
    modifier: Modifier = Modifier,
    scrimColor: Color = Color.White.copy(alpha = 0.78f),
    cornerRadius: Dp = 12.dp,
    targetPadding: Dp = 4.dp,
) {
    val animatedRect by animateRectAsState(
        targetValue = targetRect,
        animationSpec = tween(durationMillis = 250),
        label = "tutorialSpotlightRect",
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        drawRect(color = scrimColor)

        val paddingPx = targetPadding.toPx()
        val padded = animatedRect.inflate(paddingPx)
        val radiusPx = cornerRadius.toPx()

        drawRoundRect(
            color = Color.Transparent,
            topLeft = padded.topLeft,
            size = padded.size,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            blendMode = BlendMode.Clear,
        )
    }
}
```

#### Chặn chạm ngoài lỗ khoét nhưng vẫn cho chạm thật vào Target (`TutorialTouchBlocker`)

Trong Jetpack Compose, một `Box` toàn màn hình có `Modifier.pointerInput` đè lên trên sẽ chặn luôn thao tác đi xuống sibling bên dưới kể cả khi không gọi `consume()`. Vì vậy, khi cần chế độ chạm xuyên qua lỗ khoét (`PASS_THROUGH_TARGET`), ta dùng `Layout` dựng **4 tấm chắn bao quanh `targetRect`** (Top, Bottom, Left, Right):

```kotlin
// core/ui/src/main/java/com/example/upk/core/ui/tutorial/TutorialTouchBlocker.kt
package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

enum class TutorialTouchMode {
    PASS_THROUGH_TARGET,
    INTERCEPT_ALL,
}

@Composable
fun TutorialTouchBlocker(
    targetRect: Rect,
    touchMode: TutorialTouchMode,
    modifier: Modifier = Modifier,
) {
    if (touchMode == TutorialTouchMode.INTERCEPT_ALL) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .consumeAllPointerEvents(),
        )
        return
    }

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            // 0: Top, 1: Bottom, 2: Left, 3: Right
            repeat(4) {
                Box(modifier = Modifier.consumeAllPointerEvents())
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight

        val left = targetRect.left.roundToInt().coerceIn(0, width)
        val top = targetRect.top.roundToInt().coerceIn(0, height)
        val right = targetRect.right.roundToInt().coerceIn(left, width)
        val bottom = targetRect.bottom.roundToInt().coerceIn(top, height)

        val topPlaceable = measurables[0].measure(Constraints.fixed(width, top))
        val bottomPlaceable = measurables[1].measure(
            Constraints.fixed(width, (height - bottom).coerceAtLeast(0)),
        )
        val leftPlaceable = measurables[2].measure(
            Constraints.fixed(left, (bottom - top).coerceAtLeast(0)),
        )
        val rightPlaceable = measurables[3].measure(
            Constraints.fixed((width - right).coerceAtLeast(0), (bottom - top).coerceAtLeast(0)),
        )

        layout(width, height) {
            topPlaceable.place(0, 0)
            bottomPlaceable.place(0, bottom)
            leftPlaceable.place(0, top)
            rightPlaceable.place(right, top)
        }
    }
}

private fun Modifier.consumeAllPointerEvents(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}
```

---

### 4.6. `TutorialOverlay` có Settle Check & Tự đặt vị trí Tooltip (`:core:ui`)

Để tránh nhấp nháy hoặc khoét lệch trong lúc chuyển màn hình / trượt BottomSheet, `TutorialOverlay` đợi `targetBoundsInWindow` ổn định trong một khoảng ngắn (`settleDelayMs = 80L`) rồi mới hiển thị và kích hoạt `onDisplayed`:

```kotlin
// core/ui/src/main/java/com/example/upk/core/ui/tutorial/TutorialOverlay.kt
package com.example.upk.core.ui.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class TutorialTooltipContent(
    val title: String,
    val description: String,
    val nextLabel: String,
    val touchMode: TutorialTouchMode = TutorialTouchMode.PASS_THROUGH_TARGET,
)

@Composable
fun TutorialOverlay(
    stepKey: Any?,
    targetBoundsInWindow: Rect?,
    content: TutorialTooltipContent?,
    onNextClick: () -> Unit,
    onDismissClick: () -> Unit,
    onDisplayed: () -> Unit = {},
    settleDelayMs: Long = 80L,
    modifier: Modifier = Modifier,
) {
    var settledBounds by remember(stepKey) { mutableStateOf<Rect?>(null) }
    val currentOnDisplayed by rememberUpdatedState(onDisplayed)

    LaunchedEffect(stepKey, targetBoundsInWindow) {
        if (stepKey == null || targetBoundsInWindow == null) {
            settledBounds = null
            return@LaunchedEffect
        }
        if (settleDelayMs > 0L) {
            delay(settleDelayMs)
        }
        settledBounds = targetBoundsInWindow
        currentOnDisplayed()
    }

    val activeBounds = settledBounds ?: return
    if (content == null) return

    BackHandler(onBack = onDismissClick)

    var overlayOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var overlayHeightPx by remember { mutableIntStateOf(0) }
    var tooltipHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val spacingPx = with(density) { 16.dp.roundToPx() }

    val localTargetRect = activeBounds.translate(-overlayOriginInWindow)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOriginInWindow = coords.positionInWindow()
                overlayHeightPx = coords.size.height
            },
    ) {
        SpotlightScrim(targetRect = localTargetRect)

        TutorialTouchBlocker(
            targetRect = localTargetRect,
            touchMode = content.touchMode,
        )

        TapHintIndicator(center = localTargetRect.center)

        val spaceBelow = overlayHeightPx - localTargetRect.bottom.roundToInt()
        val placeAbove = tooltipHeightPx > 0 && spaceBelow < tooltipHeightPx + spacingPx * 2
        val tooltipTopPx = if (placeAbove) {
            (localTargetRect.top.roundToInt() - tooltipHeightPx - spacingPx).coerceAtLeast(spacingPx)
        } else {
            (localTargetRect.bottom.roundToInt() + spacingPx)
                .coerceAtMost((overlayHeightPx - tooltipHeightPx - spacingPx).coerceAtLeast(spacingPx))
        }

        TutorialTooltipCard(
            title = content.title,
            description = content.description,
            nextLabel = content.nextLabel,
            onNextClick = onNextClick,
            onDismissClick = onDismissClick,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .offset { IntOffset(x = 0, y = tooltipTopPx) }
                .onSizeChanged { tooltipHeightPx = it.height },
        )
    }
}
```

> **Gợi ý cho `TapHintIndicator`:** dùng `rememberInfiniteTransition` animate bán kính + `alpha` của 2 vòng tròn đồng tâm và đặt icon bàn tay (`VectorDrawable`) hơi lệch xuống góc phải-dưới tâm target để không che chữ trên nút. Không gắn `pointerInput` / `clickable` lên `TapHintIndicator` để tránh chặn cú chạm xuyên lỗ khoét.

---

### 4.7. Triển khai màn Sandbox / Demo — Mô hình mặc định (`XxxContent` + `TutorialXxxViewModel`)

Đây là khuôn mẫu chuẩn áp dụng cho mọi tính năng cần hướng dẫn người dùng mới trong UPK.

#### Bước 1: Tách màn hình thật thành Stateless `PlayerContent`

`PlayerContent` thuần UI, gắn sẵn `.tutorialTarget(...)`. Trên màn thật (`PlayerScreen`), không có `LocalTutorialOverlayState`, nên `.tutorialTarget(...)` bỏ qua ngay lập tức và `PlayerViewModel` hoàn toàn sạch:

```kotlin
// feature/<name>/ui/.../PlayerScreen.kt
@Composable
fun PlayerScreen(
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PlayerContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
fun PlayerContent(
    uiState: PlayerUiState,
    onIntent: (PlayerIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Render UI from uiState and dispatch PlayerIntent via onIntent.
    // Attach Modifier.tutorialTarget(TutorialTargetId.PLAYER_PLAY_BUTTON), etc.
}
```

#### Bước 2: Tạo `TutorialPlayerViewModel` nuôi dữ liệu mẫu & điều khiển step

Tuân thủ quy ước ViewModel của UPK: một `StateFlow<TutorialPlayerUiState>` duy nhất và một `sealed interface TutorialPlayerIntent` đi qua `onIntent(intent)`:

```kotlin
// feature/<name>/ui/.../TutorialPlayerViewModel.kt
package com.example.upk.player.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.upk.core.ui.tutorial.TutorialTargetKey
import com.example.upk.tutorial.domain.models.TutorialFlow
import com.example.upk.tutorial.domain.usecases.CompleteTutorialUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PlayerTutorialTarget : TutorialTargetKey {
    PLAY_BUTTON,
    SEEK_BAR,
    REWIND_BUTTON,
    CLOSE_SHEET_BUTTON,
}

enum class PlayerSandboxStep(val targetKey: PlayerTutorialTarget) {
    PLAY_TRACK(PlayerTutorialTarget.PLAY_BUTTON),
    SEEK_TIMELINE(PlayerTutorialTarget.SEEK_BAR),
    PLAY_EFFECT(PlayerTutorialTarget.REWIND_BUTTON),
    CLOSE_SHEET(PlayerTutorialTarget.CLOSE_SHEET_BUTTON),
}

data class TutorialPlayerUiState(
    val playerState: PlayerUiState = samplePlayerUiState(),
    val currentStep: PlayerSandboxStep? = PlayerSandboxStep.PLAY_TRACK,
    val isFinished: Boolean = false,
)

sealed interface TutorialPlayerIntent {
    data class PlayerAction(val intent: PlayerIntent) : TutorialPlayerIntent
    data object NextClicked : TutorialPlayerIntent
    data object SkipClicked : TutorialPlayerIntent
    data class StepDisplayed(val step: PlayerSandboxStep) : TutorialPlayerIntent
}

@HiltViewModel
class TutorialPlayerViewModel @Inject constructor(
    private val completeTutorial: CompleteTutorialUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TutorialPlayerUiState())
    val uiState: StateFlow<TutorialPlayerUiState> = _uiState.asStateFlow()

    private var lastDisplayedStep: PlayerSandboxStep? = null

    fun onIntent(intent: TutorialPlayerIntent) {
        when (intent) {
            is TutorialPlayerIntent.PlayerAction -> handlePlayerAction(intent.intent)
            TutorialPlayerIntent.NextClicked -> handleNextClicked()
            TutorialPlayerIntent.SkipClicked -> finishAndPersist()
            is TutorialPlayerIntent.StepDisplayed -> handleStepDisplayed(intent.step)
        }
    }

    private fun handlePlayerAction(action: PlayerIntent) {
        val currentStep = _uiState.value.currentStep ?: return
        when (action) {
            PlayerIntent.TogglePlay -> {
                _uiState.update { state ->
                    state.copy(playerState = state.playerState.copy(isPlaying = true))
                }
                if (currentStep == PlayerSandboxStep.PLAY_TRACK) {
                    advance(currentStep)
                }
            }
            is PlayerIntent.Seek -> {
                _uiState.update { state ->
                    state.copy(
                        playerState = state.playerState.copy(
                            positionMs = action.positionMs,
                            isEffectSheetOpen = true,
                        ),
                    )
                }
                if (currentStep == PlayerSandboxStep.SEEK_TIMELINE) {
                    advance(currentStep)
                }
            }
            is PlayerIntent.TriggerEffect -> {
                _uiState.update { state ->
                    state.copy(playerState = state.playerState.copy(activeEffectId = action.effectId))
                }
                if (currentStep == PlayerSandboxStep.PLAY_EFFECT) {
                    advance(currentStep)
                }
            }
            PlayerIntent.CloseEffectSheet -> {
                _uiState.update { state ->
                    state.copy(playerState = state.playerState.copy(isEffectSheetOpen = false))
                }
                if (currentStep == PlayerSandboxStep.CLOSE_SHEET) {
                    advance(currentStep)
                }
            }
        }
    }

    private fun handleNextClicked() {
        val currentStep = _uiState.value.currentStep ?: return
        // Apply the matching sample action so the UI demonstrates each step before advancing.
        val sampleAction = when (currentStep) {
            PlayerSandboxStep.PLAY_TRACK -> PlayerIntent.TogglePlay
            PlayerSandboxStep.SEEK_TIMELINE -> PlayerIntent.Seek(positionMs = 15_000L)
            PlayerSandboxStep.PLAY_EFFECT -> PlayerIntent.TriggerEffect(effectId = "rewind")
            PlayerSandboxStep.CLOSE_SHEET -> PlayerIntent.CloseEffectSheet
        }
        handlePlayerAction(sampleAction)
    }

    private fun handleStepDisplayed(step: PlayerSandboxStep) {
        if (_uiState.value.currentStep != step || lastDisplayedStep == step) return
        lastDisplayedStep = step
        // Track tutorial_step_viewed analytics here.
    }

    private fun advance(step: PlayerSandboxStep) {
        val next = when (step) {
            PlayerSandboxStep.PLAY_TRACK -> PlayerSandboxStep.SEEK_TIMELINE
            PlayerSandboxStep.SEEK_TIMELINE -> PlayerSandboxStep.PLAY_EFFECT
            PlayerSandboxStep.PLAY_EFFECT -> PlayerSandboxStep.CLOSE_SHEET
            PlayerSandboxStep.CLOSE_SHEET -> null
        }
        if (next == null) {
            finishAndPersist()
        } else {
            _uiState.update { it.copy(currentStep = next) }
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

#### Bước 3: Tạo `TutorialPlayerScreen` tái sử dụng 100% `PlayerContent`

```kotlin
// feature/<name>/ui/.../TutorialPlayerScreen.kt
@Composable
fun TutorialPlayerScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TutorialPlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overlayState = rememberTutorialOverlayState()
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(uiState.isFinished) {
        if (uiState.isFinished) {
            currentOnFinished()
        }
    }

    CompositionLocalProvider(LocalTutorialOverlayState provides overlayState) {
        Box(modifier = modifier.fillMaxSize()) {
            PlayerContent(
                uiState = uiState.playerState,
                onIntent = { playerIntent ->
                    viewModel.onIntent(TutorialPlayerIntent.PlayerAction(playerIntent))
                },
                modifier = Modifier.fillMaxSize(),
            )

            val step = uiState.currentStep
            TutorialOverlay(
                stepKey = step,
                targetBoundsInWindow = step?.let { overlayState.boundsFor(it.targetKey) },
                content = step?.toTooltipContent(),
                onNextClick = { viewModel.onIntent(TutorialPlayerIntent.NextClicked) },
                onDismissClick = { viewModel.onIntent(TutorialPlayerIntent.SkipClicked) },
                onDisplayed = {
                    if (step != null) {
                        viewModel.onIntent(TutorialPlayerIntent.StepDisplayed(step))
                    }
                },
            )
        }
    }
}
```

#### Bước 4: Điểm kích hoạt & Điều hướng trong `App.kt`

- Khi user bấm vào tính năng lần đầu (hoặc vừa vào màn entry): kiểm tra `ObserveTutorialCompletedUseCase(TutorialFlow.PLAYER_SANDBOX)`.
- Nếu `completed == false` -> điều hướng sang `Destination.TutorialPlayer`.
- Khi `TutorialPlayerScreen` gọi `onFinished()` -> điều hướng thay thế (`popUpTo<Destination.TutorialPlayer> { inclusive = true }`) sang màn thật `Destination.Player`, đảm bảo bấm Back sẽ không quay ngược lại màn tutorial.

---

### 4.8. Xử lý tình huống đặc biệt & Mô hình bổ sung

#### 1. `ModalBottomSheet` (Tạo Window riêng đè lên Overlay)

Trong Material 3 Compose, `ModalBottomSheet` mở trên một Android `Window` độc lập giống `Dialog`. Nếu `TutorialOverlay` chỉ nằm ngoài sheet, **BottomSheet sẽ đè lên lớp tutorial**.

- **Cách 1 (khuyên dùng nếu thiết kế cho phép):** dùng `BottomSheetScaffold` thay cho `ModalBottomSheet` -> sheet nằm chung một Window với màn hình, `TutorialOverlay` của `TutorialXxxScreen` phủ trọn cả màn hình lẫn sheet.
- **Cách 2 (bắt buộc dùng `ModalBottomSheet`):** render một `TutorialOverlay` bên trong `content` của `ModalBottomSheet` (chỉ active cho các step thuộc sheet), và chỉ bật `Modifier.tutorialTarget(enabled = sheetState.currentValue == SheetValue.Expanded && !sheetState.isAnimationRunning)`. Nhờ bước 4.4 dùng `boundsInWindow()` trừ `overlayOriginInWindow`, tọa độ khoét lỗ vẫn khớp chính xác.

#### 2. `LazyColumn` / `LazyVerticalGrid`

- Tạm khóa cuộn khi tutorial đang mở (`userScrollEnabled = currentStep == null`) để user không vô tình kéo lệch hoặc làm biến mất target.
- Nếu item mục tiêu nằm ngoài viewport, gọi `listState.animateScrollToItem(index)` trước khi bắt đầu bước đó.

#### 3. Mô hình bổ sung — `TutorialCoordinator` (chỉ khi cần luồng xuyên nhiều màn hình thật)

Nếu sau này có một flow bắt buộc chạy trên **dữ liệu thật** và đi qua **nhiều màn hình thật khác nhau** (không thể gom vào 1 màn Sandbox):

1. Thêm `TutorialCoordinator` (`@Singleton`) trong `:feature:tutorial:domain` giữ `currentStep: StateFlow<TutorialStep?>` và `commands: SharedFlow<TutorialCommand>`.
2. Cung cấp `LocalTutorialOverlayState` + `TutorialOverlay` ở root `App.kt`, và gọi `coordinator.onScreenChanged(screenName)` trong `navController.currentBackStackEntryFlow` để tự huỷ phiên tạm thời (không mark completed) nếu user rời khỏi phạm vi flow.
3. Màn hình thật không dùng `if (isTutorial)`: chỉ gửi `coordinator.onUserAction(...)` khi hành động thật thành công. Khi user bấm `Tiếp theo` trên bước có hành động thật, `onNextClicked()` **chỉ phát `TutorialCommand`** để màn hình tự chạy đúng hành động đó rồi mới advance qua `onUserAction(...)`, tránh nhảy đúp 2 bước hoặc nhảy bước khi lỗi.

---

## 5. Chiến lược Testing (chuẩn UPK)

Tuân theo `.agents/rules/testing.md`: dùng hand-written fakes (`FakeTutorialRepository`, `FakeDataStore`), tên test tiếng Anh dạng backtick mô tả hành vi.

### 5.1. Unit Tests cho `TutorialXxxViewModel` (Mô hình mặc định)

Dùng `MainDispatcherRule` + `FakeTutorialRepository`:

- `` `initial state loads sample player data and starts at first sandbox step` ``
- `` `receiving expected player intent updates sample state and advances step` ``
- `` `receiving unexpected player intent updates sample state without advancing step` ``
- `` `clicking next applies sample step action and advances step` ``
- `` `completing final step persists completed version and marks finished` ``
- `` `skipping sandbox tutorial persists completed version and marks finished` ``
- `` `stepDisplayed logs analytics only once per active step` ``

```kotlin
class TutorialPlayerViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeTutorialRepository
    private lateinit var viewModel: TutorialPlayerViewModel

    @Before
    fun setUp() {
        repository = FakeTutorialRepository()
        viewModel = TutorialPlayerViewModel(
            completeTutorial = CompleteTutorialUseCase(repository),
        )
    }

    @Test
    fun `completing final step persists completed version and marks finished`() = runTest {
        viewModel.onIntent(TutorialPlayerIntent.PlayerAction(PlayerIntent.TogglePlay))
        assertEquals(PlayerSandboxStep.SEEK_TIMELINE, viewModel.uiState.value.currentStep)

        viewModel.onIntent(TutorialPlayerIntent.PlayerAction(PlayerIntent.Seek(15_000L)))
        assertEquals(PlayerSandboxStep.PLAY_EFFECT, viewModel.uiState.value.currentStep)

        viewModel.onIntent(TutorialPlayerIntent.PlayerAction(PlayerIntent.TriggerEffect("rewind")))
        assertEquals(PlayerSandboxStep.CLOSE_SHEET, viewModel.uiState.value.currentStep)

        viewModel.onIntent(TutorialPlayerIntent.PlayerAction(PlayerIntent.CloseEffectSheet))
        assertNull(viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isFinished)
        assertEquals(
            TutorialFlow.PLAYER_SANDBOX.version,
            repository.completedVersion(TutorialFlow.PLAYER_SANDBOX.key),
        )
    }

    @Test
    fun `skipping sandbox tutorial persists completed version and marks finished`() = runTest {
        viewModel.onIntent(TutorialPlayerIntent.SkipClicked)

        assertNull(viewModel.uiState.value.currentStep)
        assertTrue(viewModel.uiState.value.isFinished)
        assertEquals(
            TutorialFlow.PLAYER_SANDBOX.version,
            repository.completedVersion(TutorialFlow.PLAYER_SANDBOX.key),
        )
    }
}
```

### 5.2. Unit Tests cho Domain UseCases & Data Layer (`:feature:tutorial:{domain,data}`)

- `ObserveTutorialCompletedUseCaseTest`: trả `false` khi chưa lưu hoặc version lưu < `flow.version`; trả `true` khi version lưu >= `flow.version`.
- `TutorialPreferencesSerializerTest`: đọc/ghi proto hợp lệ, ném `CorruptionException` khi stream hỏng.
- `TutorialLocalDataSourceImplTest`: kiểm tra lưu và cập nhật `completed_versions` qua `FakeDataStore`.
- `TutorialRepositoryImplTest`: kiểm tra `observeCompletedVersion` trả `0` khi chưa có key, trả đúng version sau khi gọi `markCompleted`.

### 5.3. Compose UI Tests (`:core:ui` & `:feature:<name>:ui` — `src/androidTest`)

Dùng `androidx.compose.ui.test.junit4.v2.createComposeRule` (truyền `settleDelayMs = 0L` trong test UI để chạy tức thì, không phụ thuộc delay):

- `` `overlay renders tooltip title description and next button when target is registered` ``
- `` `clicking next button invokes onNextClick` ``
- `` `clicking close button invokes onDismissClick` ``
- `` `touch outside spotlight cutout is blocked while touch inside cutout reaches target` ``
- `` `tutorial player screen advances steps when user interacts with highlighted target` ``

### Lệnh kiểm tra trước khi tạo PR

```bash
./gradlew :feature:tutorial:domain:testDebugUnitTest
./gradlew :feature:tutorial:data:testDebugUnitTest
./gradlew :core:ui:testDebugUnitTest
./gradlew compileDebugAndroidTestKotlin
./gradlew lintDebug
./gradlew :app:assembleDebug
```

---

## 6. Checklist Edge Cases trước khi release

- ⬜ **Xoay màn hình / đổi kích thước cửa sổ**: `onGloballyPositioned` tự cập nhật lại `Rect`, `currentStep` và `playerState` mẫu nằm trong `TutorialXxxViewModel` nên không bị mất.
- ⬜ **Edge-to-edge & System Bars**: thẻ tooltip không bị che bởi status bar hay thanh điều hướng dưới đáy.
- ⬜ **Font scale lớn (Accessibility)**: nội dung thẻ tooltip không bị cắt chữ, vẫn chừa đủ chỗ cho nút `Tiếp theo`.
- ⬜ **TalkBack / Screen Reader**: gắn `contentDescription` cho nút `X` (close), đảm bảo focus ưu tiên vào thẻ tooltip khi overlay đang mở.
- ⬜ **Nút Back hệ thống**: bấm Back trên `TutorialXxxScreen` gọi `SkipClicked` (đóng tutorial gọn gàng), và khi hoàn thành chuyển sang màn thật dùng `popUpTo(..., inclusive = true)` để bấm Back không quay lại tutorial.
- ⬜ **Hiệu năng vẽ Canvas**: không tạo object `Paint` / `Path` mới trong mỗi frame vẽ, và chỉ bật `rememberInfiniteTransition` khi `TutorialOverlay` đang hiển thị.
