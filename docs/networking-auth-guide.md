# Networking & Auth Token Refresh Guide

Concise developer reference for the Retrofit/OkHttp network stack, standardized response decoding, token refresh flow, and automatic `Accept-Language` injection in the UPK app.

---

## 1. Architecture Overview

Network infrastructure lives in `:core:data` and `:core:common`. Feature modules never depend on each other; instead, `:core:data` defines contracts (`TokenProvider`, `AppLanguageProvider`) that feature `data` modules implement and bind via Hilt:

```mermaid
flowchart LR
    FeatureData[":feature:&lt;name&gt;:data<br/>Api + RemoteDataSourceImpl"] --> CoreData[":core:data<br/>NetworkModule + RestApiClient"]
    CoreData --> CoreCommon[":core:common<br/>ApiResponseBody + ApiException"]
    AuthData[":feature:auth:data<br/>TokenProviderImpl + AuthPreferences"] -. "@Binds TokenProvider" .-> CoreData
    SettingsData[":feature:settings:data<br/>SettingsAppLanguageProviderImpl"] -. "@Binds AppLanguageProvider" .-> CoreData
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:core:common` | `com.example.upk.core.common.{network,errors}` | `ApiResponseBody`, `ApiException`, `FieldError`, `EmptyResponseBodyException`, `EmptyErrorBodyException`, `NonJsonFormatException`, `@ApplicationScope`, `@IoDispatcher` |
| `:core:data` | `com.example.upk.core.data.remote` (`.rest`, `.grpc`) | Shared: `TokenProvider`, `AppLanguageProvider`, `TokenRefreshCoordinator`. REST (`.rest`): `NetworkModule`, `RestQualifiers` (`@AuthenticatedRetrofit`, `@UnauthenticatedRetrofit`), `RestApiClient` (`RestApiClientImpl`, `RestApiClientModule`), `ApiResponse`, OkHttp interceptors (`AuthInterceptor`, `TokenAuthenticator`, `AcceptLanguageInterceptor`). gRPC (`.grpc`): `GrpcModule`, `GrpcQualifiers` (`@AuthenticatedGrpcApiClient`, `@UnauthenticatedGrpcApiClient`), `GrpcApiClient` (`GrpcApiClientImpl`), `GrpcErrorMapper`, gRPC interceptors (`GrpcAuthInterceptor`, `GrpcAcceptLanguageInterceptor`) |
| `:feature:auth:data` | `com.example.upk.auth.data` | `TokenProviderImpl`, `AuthApi` (on `@UnauthenticatedRetrofit`), `AuthRemoteDataSource`, `AuthLocalDataSource`, Proto DataStore (`auth_preferences.pb`) |
| `:feature:settings:data` | `com.example.upk.settings.data.language` | `SettingsAppLanguageProviderImpl` + `@Volatile LanguageSnapshot` feeding `Accept-Language` without blocking OkHttp threads |

---

## 2. Dual Retrofit / OkHttp Stacks

`NetworkModule` provides two separate OkHttp + Retrofit pairs, both reading `BuildConfig.API_URL` (via the `upk.secrets` convention plugin) and using `kotlinx.serialization`:

| Qualifier | Interceptors / Authenticator | Use For |
| --- | --- | --- |
| `@AuthenticatedRetrofit` (`@AuthenticatedOkHttpClient`) | `AcceptLanguageInterceptor` → `AuthInterceptor` → `TokenAuthenticator` | Endpoints requiring `Authorization: Bearer <token>` and automatic 401 refresh |
| `@UnauthenticatedRetrofit` (`@UnauthenticatedOkHttpClient`) | `AcceptLanguageInterceptor` only | Public endpoints and auth endpoints (`AuthApi` login/refresh) |

### Why two stacks?

1. **Prevents circular DI:** `TokenAuthenticator` depends on `TokenProvider` (`TokenProviderImpl`), which depends on `AuthRemoteDataSource` → `AuthApi`. Binding `AuthApi` to `@UnauthenticatedRetrofit` breaks the cycle.
2. **Prevents 401 refresh loops:** A failed token refresh returns `401` and must **not** trigger `TokenAuthenticator` again.

### Mixing authenticated and public endpoints in one feature

- **REST:** Split the feature's endpoints into two Retrofit interfaces — one created from `@AuthenticatedRetrofit` (e.g., `PaymentApi`) and one from `@UnauthenticatedRetrofit` (e.g., `PublicPaymentApi`) — and inject both into `Rest<Feature>RemoteDataSourceImpl`.
- **gRPC:** `GrpcModule` provides one shared `ManagedChannel` (with `GrpcAcceptLanguageInterceptor` only). Authentication is selected per call via `GrpcApiClient`: pass the stub to `@AuthenticatedGrpcApiClient.execute(stub) { s -> ... }` (attaches `GrpcAuthInterceptor` per call via `stub.withInterceptors(...)` and refreshes/retries once on `UNAUTHENTICATED`), or to `@UnauthenticatedGrpcApiClient.execute(stub) { s -> ... }` (no bearer token, no refresh). Because the channel itself does not depend on `TokenProvider`, `AuthService.RefreshToken` can share the same `ManagedChannel` without circular Hilt dependencies.

---

## 3. Auth Token Refresh Flow

```text
Request (AuthenticatedOkHttpClient)
 ├── AcceptLanguageInterceptor  -> adds "Accept-Language: <tag>"
 ├── AuthInterceptor            -> adds "Authorization: Bearer <accessToken>" (if present)
 └── Server returns 401
      └── TokenAuthenticator.authenticate()
           ├── Retry count > 2? -> return null (stop infinite loop)
           └── TokenRefreshCoordinator.refreshTokenBlocking(requestToken) (shared ReentrantLock)
                ├── currentToken != requestToken? -> another caller already refreshed; reuse it
                └── else -> tokenProvider.refreshToken()
                     ├── Success -> save new tokens to Proto DataStore, retry with new Bearer token
                     └── Null/Failure -> tokenProvider.clearTokens(), return null
```

### Key Classes

| File | Role |
| --- | --- |
| `AuthInterceptor.kt` | Reads `tokenProvider.getAccessToken()` and attaches `Authorization: Bearer <token>` when non-empty |
| `TokenAuthenticator.kt` | Handles HTTP `401`, caps retries at 2 prior responses, and delegates refresh/clear coordination to `TokenRefreshCoordinator` |
| `TokenRefreshCoordinator.kt` | Single shared `ReentrantLock` coordinating double-checked token refresh and `clearTokens()` across REST (blocking) and coroutine/gRPC (`@IoDispatcher`) callers |
| `TokenProvider.kt` | Synchronous contract (`getAccessToken`, `refreshToken`, `clearTokens`) consumed by OkHttp |
| `TokenProviderImpl.kt` | Bridges OkHttp's synchronous callbacks to Proto DataStore (`auth_preferences.pb`) and `AuthRemoteDataSource.refreshToken(...)` |

---

## 4. `RestApiClient` & Standard Error Mapping

Every Retrofit remote data source injects `RestApiClient` (composition) and calls one of four methods depending on what the endpoint returns. All four methods offload execution onto `@IoDispatcher` so network calls, JSON decoding, and error-body parsing are main-safe:

| Method | Return Type | When to Use |
| --- | --- | --- |
| `execute { ... }` | `Result<T>` | Default choice — unwraps `data` from `Response<ApiResponseBody.Success<T>>`. |
| `executeForResponse { ... }` | `Result<ApiResponse<T>>` | When HTTP metadata (`code`, `headers` such as `Location`/`ETag`, or envelope `message`) is needed alongside `data`. |
| `executeNoContent { ... }` | `Result<Unit>` | Endpoints succeeding without a JSON payload (`Response<Unit>`, e.g., HTTP 204). |
| `executeRaw { ... }` | `Result<Response<ResponseBody>>` | Endpoints not returning the standard JSON envelope (e.g., file downloads, binary streams, plain text, or empty responses whose headers must be inspected). |

### Envelope & Exception Mapping

- **2xx with JSON envelope (`Response<ApiResponseBody.Success<T>>`):** decoded by Retrofit's `kotlinx.serialization` converter and unwrapped by `RestApiClient`.
- **2xx with null body on a typed envelope (e.g., HTTP 204/205):** fails with `EmptyResponseBodyException(httpCode)` (blank HTTP 200 bodies on JSON endpoints fail with `SerializationException`).
- **2xx no-content (`Response<Unit>` via `executeNoContent`):** succeeds with `Result.success(Unit)` via Retrofit's built-in `Unit` converter.
- **Non-2xx with JSON body:** decoded as `ApiResponseBody.Failure(message, code, fieldErrors)` and mapped to `ApiException`.
- **Non-2xx with blank body:** fails with `EmptyErrorBodyException(httpCode, httpMessage)`.
- **Non-2xx with non-JSON body (e.g., proxy HTML):** fails with `NonJsonFormatException(httpCode, rawBody, cause)`.
- **Coroutine cancellation:** `RestApiClientImpl` calls `currentCoroutineContext().ensureActive()` inside `catch (e: Exception)` so `CancellationException` is never swallowed into `Result.failure`.

---

## 5. Automatic `Accept-Language` Header

Both `@AuthenticatedOkHttpClient` and `@UnauthenticatedOkHttpClient` install `AcceptLanguageInterceptor`.

- `SettingsAppLanguageProviderImpl` collects `SettingsLocalDataSource.observeLanguageTag()` on `@ApplicationScope`, falling back to `Locale.getDefault().toLanguageTag()` when blank.
- Updates are written to `LanguageSnapshot` (an in-memory `@Volatile` holder).
- `AcceptLanguageInterceptor` reads `appLanguageProvider.getLanguageTag()` synchronously from memory — zero DataStore I/O on OkHttp threads.

---

## 6. Adding a New Remote Endpoint (3 Steps)

### Step 1: Define the typed Retrofit API

Retrofit's `kotlinx.serialization` converter decodes the JSON envelope directly, so service methods return `Response<ApiResponseBody.Success<Dto>>` (or `Response<Unit>` for no-content endpoints and `Response<ResponseBody>` for non-envelope raw endpoints):

```kotlin
interface ProfileApi {
    @GET("v1/profile")
    suspend fun getProfile(): Response<ApiResponseBody.Success<ProfileDto>>
}
```

### Step 2: Provide the API with the right Retrofit qualifier

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object ProfileApiModule {
    @Provides
    @Singleton
    fun provideProfileApi(@AuthenticatedRetrofit retrofit: Retrofit): ProfileApi {
        return retrofit.create(ProfileApi::class.java)
    }
}
```

### Step 3: Inject `RestApiClient` in the remote data source

```kotlin
@Singleton
class ProfileRemoteDataSourceImpl @Inject constructor(
    private val profileApi: ProfileApi,
    private val restApiClient: RestApiClient,
) : ProfileRemoteDataSource {

    override suspend fun getProfile(): Result<ProfileDto> =
        restApiClient.execute { profileApi.getProfile() }
}
```

---

## 7. Conventions & Gotchas

- **Return typed `Response<...>` envelopes in Retrofit interfaces:** Wrap JSON DTOs in `Response<ApiResponseBody.Success<T>>` (use `Response<Unit>` for 204/no-content and `Response<ResponseBody>` only for non-envelope raw endpoints) so Retrofit handles success deserialization while `RestApiClient` handles unwrapping and error mapping.
- **Pick the right Retrofit qualifier:** Auth/public endpoints must use `@UnauthenticatedRetrofit`; user-authenticated endpoints use `@AuthenticatedRetrofit`. When a feature mixes authenticated and public endpoints, split them into two Retrofit interfaces and inject both into the remote data source.
- **Pass gRPC stubs through `GrpcApiClient`:** Always invoke RPCs on the stub parameter passed into `grpcApiClient.execute(stub) { s -> ... }` (or `executeStream(stub) { s -> ... }`) rather than referencing the original stub field directly. `@AuthenticatedGrpcApiClient` attaches `GrpcAuthInterceptor` and refreshes/retries once on `UNAUTHENTICATED`; `@UnauthenticatedGrpcApiClient` omits bearer metadata and skips refresh (including for `AuthService.RefreshToken`).
- **Never hardcode `API_URL`:** `NetworkModule` reads `BuildConfig.API_URL` populated from `secrets.properties` via `upk.secrets`.
- **No sensitive logging in release:** Keep OkHttp logging at `BASIC` or lower in release builds; never log `Authorization` headers or tokens.

---

## 8. Running Networking & Auth Tests

```bash
./gradlew :core:data:testDebugUnitTest
./gradlew :feature:auth:data:testDebugUnitTest
./gradlew :feature:payment:data:testDebugUnitTest
./gradlew :feature:settings:data:testDebugUnitTest
```
