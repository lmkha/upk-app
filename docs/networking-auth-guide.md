# Networking & Auth Token Refresh Guide

Concise developer reference for the Retrofit/OkHttp network stack, standardized response decoding, token refresh flow, and automatic `Accept-Language` injection in the UPK app.

---

## 1. Architecture Overview

Network infrastructure lives in `:core:data` and `:core:common`. Feature modules never depend on each other; instead, `:core:data` defines contracts (`TokenStore`, `TokenRefresher`, `AppLanguageProvider`) that feature `data` modules implement and bind via Hilt:

```mermaid
flowchart LR
    FeatureData[":feature:&lt;name&gt;:data<br/>Api + RemoteDataSourceImpl"] --> CoreData[":core:data<br/>NetworkModule + RestClient"]
    CoreData --> CoreCommon[":core:common<br/>ApiResponseBody + ApiException"]
    AuthData[":feature:auth:data<br/>TokenStoreImpl + TokenRefresherImpl + AuthPreferences"] -. "@Binds TokenStore / @Provides TokenRefresher" .-> CoreData
    SettingsData[":feature:settings:data<br/>SettingsAppLanguageProviderImpl"] -. "@Binds AppLanguageProvider" .-> CoreData
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:core:common` | `com.example.upk.core.common.{network,errors}` | `ApiResponseBody`, `ApiException`, `FieldError`, `EmptyResponseBodyException`, `EmptyErrorBodyException`, `NonJsonFormatException`, `@ApplicationScope`, `@IoDispatcher` |
| `:core:data` | `com.example.upk.core.data.remote` (`.rest`, `.grpc`) | Shared: `TokenStore`, `TokenRefresher` (`@RestTokenRefresher`, `@GrpcTokenRefresher`), `RefreshedTokens`, `AppLanguageProvider`, `TokenRefreshCoordinator`. REST (`.rest`): `NetworkModule` (shared OkHttp `ConnectionPool` and `Dispatcher`), `RestQualifiers` (`@AuthenticatedRetrofit`, `@UnauthenticatedRetrofit`), `RestClient` (`RestClientFactory`), `ApiResponse`, OkHttp interceptors (`AuthInterceptor`, `TokenAuthenticator`, `AcceptLanguageInterceptor`). gRPC (`.grpc`): `GrpcModule` (single shared `ManagedChannel`), `AuthenticatedGrpcClient` (`AuthenticatedGrpcClientFactory`), `UnauthenticatedGrpcClient` (`UnauthenticatedGrpcClientFactory`), `GrpcExecution`, `GrpcErrorMapper`, gRPC interceptors (`GrpcAuthInterceptor`, `GrpcAcceptLanguageInterceptor`) |
| `:feature:auth:data` | `com.example.upk.auth.data` | `TokenStoreImpl`, `TokenRefresherImpl`, `RestClient<AuthApi>` (bound to `@UnauthenticatedRetrofit`), `UnauthenticatedGrpcClient<AuthServiceCoroutineStub>`, `AuthRemoteDataSource`, `AuthLocalDataSource`, Proto DataStore (`auth_preferences.pb`) |
| `:feature:settings:data` | `com.example.upk.settings.data.language` | `SettingsAppLanguageProviderImpl` + `@Volatile LanguageSnapshot` feeding `Accept-Language` without blocking OkHttp threads |

---

## 2. Dual Retrofit / OkHttp Stacks

`NetworkModule` provides two Retrofit instances backed by a shared OkHttp `ConnectionPool` and `Dispatcher`. `@AuthenticatedOkHttpClient` is derived from `@UnauthenticatedOkHttpClient` via `baseClient.newBuilder()` so both stacks reuse TCP/TLS connections while keeping auth interceptors strictly isolated. Both Retrofit instances read `BuildConfig.API_URL` (via the `upk.secrets` convention plugin) and use `kotlinx.serialization`:

| Qualifier | Interceptors / Authenticator | Use For |
| --- | --- | --- |
| `@AuthenticatedRetrofit` (`@AuthenticatedOkHttpClient`) | `AcceptLanguageInterceptor` → `AuthInterceptor` → `TokenAuthenticator` | Endpoints requiring `Authorization: Bearer <token>` and automatic 401 refresh |
| `@UnauthenticatedRetrofit` (`@UnauthenticatedOkHttpClient`) | `AcceptLanguageInterceptor` only | Public endpoints and auth endpoints (`AuthApi` login/refresh) |

### Why two stacks?

1. **Prevents circular DI:** `TokenAuthenticator` depends on `TokenRefreshCoordinator` (which depends only on `TokenStore` and `@IoDispatcher`) and `@RestTokenRefresher TokenRefresher` (`TokenRefresherImpl` → `RestAuthRemoteDataSourceImpl` → `RestClient<AuthApi>`). Providing `RestClient<AuthApi>` via `RestClientFactory.create(unauthenticatedRetrofit, AuthApi::class.java)` breaks the cycle because `RestClientFactory` does not depend on either Retrofit instance.
2. **Prevents 401 refresh loops:** A failed token refresh returns `401` and must **not** trigger `TokenAuthenticator` again.

### Mixing authenticated and public endpoints in one feature

Both transports wrap their underlying service client/stub in scoped holders so feature data sources never hold raw Retrofit interfaces or raw gRPC stubs:

- **REST:** Split endpoints with different auth policies into dedicated Retrofit interfaces (e.g., `PaymentApi` for authenticated calls and `PublicPaymentApi` for public calls). In DI, wrap each interface with `RestClientFactory.create(retrofit, XxxApi::class.java)` using `@AuthenticatedRetrofit` or `@UnauthenticatedRetrofit` to expose `RestClient<XxxApi>`. Remote data sources hold only `RestClient<XxxApi>` (never the raw Retrofit interface) and call `execute`, `executeForResponse`, `executeNoContent`, or `executeRaw` directly under that interface's single compile-time auth policy. Auth services (such as `AuthApi.refreshToken`) pass `@UnauthenticatedRetrofit` into `RestClientFactory.create(retrofit, AuthApi::class.java)`, keeping the Hilt graph free of cycles.
- **gRPC:** `GrpcModule` provides one shared `ManagedChannel` (with `GrpcAcceptLanguageInterceptor` only). In DI, wrap stubs with `AuthenticatedGrpcClientFactory.create(stub)` (`AuthenticatedGrpcClient<S>`, attaches pre-built `GrpcAuthInterceptor` and refreshes/retries once on `UNAUTHENTICATED`) for authenticated RPCs, or `UnauthenticatedGrpcClientFactory.create(stub)` (`UnauthenticatedGrpcClient<S>`, no bearer token, no refresh) for public endpoints and auth services (such as `AuthService.RefreshToken`), keeping the Hilt graph free of cycles. Both expose the same `execute` and `executeStream` API, so mixed-auth features inject both clients directly without needing Hilt qualifiers.

---

## 3. Auth Token Refresh Flow

```text
Request (AuthenticatedOkHttpClient)
 ├── AcceptLanguageInterceptor  -> adds "Accept-Language: <tag>"
 ├── AuthInterceptor            -> adds "Authorization: Bearer <accessToken>" (if present)
 └── Server returns 401
      └── TokenAuthenticator.authenticate()
           ├── Retry count > 2? -> return null (stop infinite loop)
           └── TokenRefreshCoordinator.refreshTokenBlocking(requestToken, restTokenRefresher) (shared ReentrantLock)
                ├── currentToken != requestToken? -> another caller already refreshed; reuse it
                ├── currentRefreshToken null/empty? -> tokenStore.clearTokens(), return null
                └── else -> refresher.refresh(currentRefreshToken)
                     ├── Success -> tokenStore.saveTokens(access, refresh), retry with new Bearer token
                     └── Failure -> tokenStore.clearTokens(), return null
```

### Key Classes

| File | Role |
| --- | --- |
| `AuthInterceptor.kt` | Reads `tokenStore.getAccessToken()` and attaches `Authorization: Bearer <token>` when non-empty |
| `TokenAuthenticator.kt` | Handles HTTP `401`, caps retries at 2 prior responses, and passes `@RestTokenRefresher` into `TokenRefreshCoordinator` |
| `TokenRefreshCoordinator.kt` | Single shared `ReentrantLock` owning double-checked token refresh, persistence via `TokenStore`, and `clearTokens()` across REST (blocking) and coroutine/gRPC (`@IoDispatcher`) callers |
| `TokenStore.kt` | Synchronous local persistence contract (`getAccessToken`, `getRefreshToken`, `saveTokens`, `clearTokens`) with no remote dependencies |
| `TokenStoreImpl.kt` | Bridges `TokenStore`'s synchronous callbacks to `AuthLocalDataSource` (Proto DataStore `auth_preferences.pb`) |
| `TokenRefresher.kt` | Suspending remote refresh contract (`refresh(refreshToken): Result<RefreshedTokens>`) plus `@RestTokenRefresher` and `@GrpcTokenRefresher` qualifiers |
| `TokenRefresherImpl.kt` | Thin adapter wrapping a single transport-specific `AuthRemoteDataSource` into `TokenRefresher` (no branching) |

---

## 4. `RestClient` & Standard Error Mapping

Every Retrofit remote data source injects one `RestClient<XxxApi>` per Retrofit interface (each interface bound to either `@AuthenticatedRetrofit` or `@UnauthenticatedRetrofit`) and calls one of four methods depending on what the endpoint returns. All four methods offload execution onto `@IoDispatcher` inside `RestClientImpl` so network calls, JSON decoding, and error-body parsing are main-safe:

| Method | Return Type | When to Use |
| --- | --- | --- |
| `execute { api -> ... }` | `Result<T>` | Default choice — unwraps `data` from `Response<ApiResponseBody.Success<T>>`. |
| `executeForResponse { api -> ... }` | `Result<ApiResponse<T>>` | When HTTP metadata (`code`, `headers` such as `Location`/`ETag`, or envelope `message`) is needed alongside `data`. |
| `executeNoContent { api -> ... }` | `Result<Unit>` | Endpoints succeeding without a JSON payload (`Response<Unit>`, e.g., HTTP 204). |
| `executeRaw { api -> ... }` | `Result<Response<ResponseBody>>` | Endpoints not returning the standard JSON envelope (e.g., file downloads, binary streams, plain text, or empty responses whose headers must be inspected). |

### Envelope & Exception Mapping

- **2xx with JSON envelope (`Response<ApiResponseBody.Success<T>>`):** decoded by Retrofit's `kotlinx.serialization` converter and unwrapped by `RestClient`.
- **2xx with null body on a typed envelope (e.g., HTTP 204/205):** fails with `EmptyResponseBodyException(httpCode)` (blank HTTP 200 bodies on JSON endpoints fail with `SerializationException`).
- **2xx no-content (`Response<Unit>` via `executeNoContent`):** succeeds with `Result.success(Unit)` via Retrofit's built-in `Unit` converter.
- **Non-2xx with JSON body:** decoded as `ApiResponseBody.Failure(message, code, fieldErrors)` and mapped to `ApiException`.
- **Non-2xx with blank body:** fails with `EmptyErrorBodyException(httpCode, httpMessage)`.
- **Non-2xx with non-JSON body (e.g., proxy HTML):** fails with `NonJsonFormatException(httpCode, rawBody, cause)`.
- **Coroutine cancellation:** `RestClientImpl` calls `currentCoroutineContext().ensureActive()` inside `catch (e: Exception)` so `CancellationException` is never swallowed into `Result.failure`.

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

### Step 2: Provide a scoped `RestClient`

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object ProfileApiModule {
    @Provides
    @Singleton
    fun provideProfileRestClient(
        @AuthenticatedRetrofit retrofit: Retrofit,
        factory: RestClientFactory,
    ): RestClient<ProfileApi> {
        return factory.create(retrofit, ProfileApi::class.java)
    }
}
```

For public endpoints (such as `PublicPaymentApi`) or auth services (such as `AuthApi`), inject `@UnauthenticatedRetrofit` into the provider instead.

### Step 3: Inject `RestClient` in the remote data source

```kotlin
@Singleton
class ProfileRemoteDataSourceImpl @Inject constructor(
    private val profileRestClient: RestClient<ProfileApi>,
) : ProfileRemoteDataSource {

    override suspend fun getProfile(): Result<ProfileDto> =
        profileRestClient.execute { api -> api.getProfile() }
}
```

---

## 7. Conventions & Gotchas

- **Return typed `Response<...>` envelopes in Retrofit interfaces:** Wrap JSON DTOs in `Response<ApiResponseBody.Success<T>>` (use `Response<Unit>` for 204/no-content and `Response<ResponseBody>` only for non-envelope raw endpoints) so Retrofit handles success deserialization while `RestClient` handles unwrapping and error mapping.
- **Hold scoped `RestClient` instances, not raw Retrofit interfaces:** Split mixed-auth features into separate Retrofit interfaces (e.g., `PaymentApi` vs `PublicPaymentApi`) and wrap each interface in DI via `RestClientFactory.create(retrofit, XxxApi::class.java)` with `@AuthenticatedRetrofit` or `@UnauthenticatedRetrofit`, so remote data sources never hold raw API interfaces and each interface has one compile-time auth policy.
- **Hold scoped gRPC clients, not raw stubs:** In feature DI modules, wrap stubs via `AuthenticatedGrpcClientFactory.create(stub)` for authenticated RPCs and `UnauthenticatedGrpcClientFactory.create(stub)` for public endpoints and auth services so remote data sources never hold raw stubs and cannot invoke an RPC with the wrong auth policy at compile time.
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
