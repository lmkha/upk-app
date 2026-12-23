# Networking & Auth Token Refresh Guide

Concise developer reference for the Retrofit/OkHttp network stack, standardized response decoding, token refresh flow, and automatic `Accept-Language` injection in the UPK app.

---

## 1. Architecture Overview

Network infrastructure lives in `:core:data` and `:core:common`. Feature modules never depend on each other; instead, `:core:data` defines contracts (`TokenProvider`, `AppLanguageProvider`) that feature `data` modules implement and bind via Hilt:

```mermaid
flowchart LR
    FeatureData[":feature:&lt;name&gt;:data<br/>Api + RemoteDataSourceImpl"] --> CoreData[":core:data<br/>NetworkModule + RestRemoteDataSource"]
    CoreData --> CoreCommon[":core:common<br/>ApiResponseBody + ApiException"]
    AuthData[":feature:auth:data<br/>TokenProviderImpl + AuthPreferences"] -. "@Binds TokenProvider" .-> CoreData
    SettingsData[":feature:settings:data<br/>SettingsAppLanguageProviderImpl"] -. "@Binds AppLanguageProvider" .-> CoreData
```

| Module | Package | Responsibility |
| --- | --- | --- |
| `:core:common` | `com.example.upk.core.common.{network,errors}` | `ApiResponseBody`, `ApiException`, `FieldError`, `EmptyResponseBodyException`, `EmptyErrorBodyException`, `NonJsonFormatException`, `@ApplicationScope`, `@IoDispatcher` |
| `:core:data` | `com.example.upk.core.data.remote` (`.rest`, `.grpc`) | Shared: `TokenProvider`, `AppLanguageProvider`, `TokenRefreshCoordinator`. REST (`.rest`): `NetworkModule`, `RestQualifiers` (`@AuthenticatedRetrofit`, `@UnauthenticatedRetrofit`), `RestRemoteDataSource`, `ApiResponse`, OkHttp interceptors (`AuthInterceptor`, `TokenAuthenticator`, `AcceptLanguageInterceptor`). gRPC (`.grpc`): `GrpcModule`, `GrpcQualifiers` (`@AuthenticatedGrpcChannel`, `@UnauthenticatedGrpcChannel`), `GrpcRemoteDataSource`, `GrpcErrorMapper`, gRPC interceptors (`GrpcAuthInterceptor`, `GrpcAcceptLanguageInterceptor`) |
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

## 4. `RestRemoteDataSource` & Standard Error Mapping

Every Retrofit remote data source extends `RestRemoteDataSource(json, ioDispatcher)` and calls one of three helper methods depending on what the endpoint returns. All three helpers offload execution onto `ioDispatcher` so response/error body reading and JSON decoding are main-safe:

| Method | Return Type | When to Use |
| --- | --- | --- |
| `execute<T> { ... }` | `Result<T>` | Default choice — decodes `ApiResponseBody.Success<T>` and unwraps `data`. Use `execute<Unit>` for empty 204 responses. |
| `executeForResponse<T> { ... }` | `Result<ApiResponse<T>>` | When HTTP metadata (`code`, `headers` such as `Location`/`ETag`, or envelope `message`) is needed alongside `data`. |
| `executeRaw { ... }` | `Result<Response<ResponseBody>>` | Endpoints that do not return the standard JSON envelope (e.g., file downloads, binary streams, plain text). |

### Envelope & Exception Mapping

- **2xx with JSON body:** decoded as `ApiResponseBody.Success<T>(data, message)`.
- **2xx with blank body:** succeeds when `T` is `Unit`; otherwise fails with `EmptyResponseBodyException(httpCode)`.
- **Non-2xx with JSON body:** decoded as `ApiResponseBody.Failure(message, code, fieldErrors)` and mapped to `ApiException`.
- **Non-2xx with blank body:** fails with `EmptyErrorBodyException(httpCode, httpMessage)`.
- **Non-2xx with non-JSON body (e.g., proxy HTML):** fails with `NonJsonFormatException(httpCode, rawBody, cause)`.
- **Coroutine cancellation:** `executeRaw` calls `currentCoroutineContext().ensureActive()` inside `catch (e: Exception)` so `CancellationException` is never swallowed into `Result.failure`.

---

## 5. Automatic `Accept-Language` Header

Both `@AuthenticatedOkHttpClient` and `@UnauthenticatedOkHttpClient` install `AcceptLanguageInterceptor`.

- `SettingsAppLanguageProviderImpl` collects `SettingsLocalDataSource.observeLanguageTag()` on `@ApplicationScope`, falling back to `Locale.getDefault().toLanguageTag()` when blank.
- Updates are written to `LanguageSnapshot` (an in-memory `@Volatile` holder).
- `AcceptLanguageInterceptor` reads `appLanguageProvider.getLanguageTag()` synchronously from memory — zero DataStore I/O on OkHttp threads.

---

## 6. Adding a New Remote Endpoint (3 Steps)

### Step 1: Define the Retrofit API returning `Response<ResponseBody>`

`RestRemoteDataSource` decodes the JSON envelope itself, so Retrofit service methods return `Response<ResponseBody>`:

```kotlin
interface ProfileApi {
    @GET("v1/profile")
    suspend fun getProfile(): Response<ResponseBody>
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

### Step 3: Extend `RestRemoteDataSource`

```kotlin
@Singleton
class ProfileRemoteDataSourceImpl @Inject constructor(
    private val profileApi: ProfileApi,
    json: Json,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : RestRemoteDataSource(json, ioDispatcher), ProfileRemoteDataSource {

    override suspend fun getProfile(): Result<ProfileDto> =
        execute { profileApi.getProfile() }
}
```

---

## 7. Conventions & Gotchas

- **Always return `Response<ResponseBody>` in Retrofit interfaces:** Returning a DTO directly bypasses `RestRemoteDataSource`'s `ApiResponseBody` envelope decoding and error mapping.
- **Pick the right Retrofit qualifier:** Auth/public endpoints must use `@UnauthenticatedRetrofit`; user-authenticated endpoints use `@AuthenticatedRetrofit`.
- **Never hardcode `API_URL`:** `NetworkModule` reads `BuildConfig.API_URL` populated from `secrets.properties` via `upk.secrets`.
- **No sensitive logging in release:** Keep OkHttp logging at `BASIC` or lower in release builds; never log `Authorization` headers or tokens.

---

## 8. Running Networking & Auth Tests

```bash
./gradlew :core:data:testDebugUnitTest
./gradlew :feature:auth:data:testDebugUnitTest
./gradlew :feature:settings:data:testDebugUnitTest
```
