---
trigger: glob
globs: "**/data/src/main/**"
description: "Data layer rules for repositories, Proto DataStore, Retrofit remote data sources, and Hilt DI."
---

# Data layer rules

Applies to `core/data` and every `feature/<name>/data` module.

## Package layout

```text
di/                   Hilt module: @Binds impl -> interface, @Provides for DataStore/Retrofit services
repository/           <Feature>RepositoryImpl implementing the domain interface
local/datasource/     <Feature>LocalDataSource interface + Impl (DataStore access)
local/datastore/      proto Serializer objects
remote/api/           Retrofit API interface (<Feature>Api)
remote/datasource/    <Feature>RemoteDataSource interface + Impl injecting scoped RestClient / AuthenticatedGrpcClient / UnauthenticatedGrpcClient
remote/dto/           response DTOs
remote/payloads/      request bodies
```

`feature/settings/data` and `feature/auth/data` are the reference. `feature/payment/data` predates this layout (flat `api/`, `datasource/`, `dto/` and three Hilt modules); do not copy it for new code, and do not restructure it unless asked.

## Repositories

- Implement the domain interface; constructor-inject data sources only, never `Context`.
- Map at the boundary: proto/DTO -> domain model inside the repository, in private `mapToDomainXxx` / `mapToProtoXxx` functions. Domain models never leak proto or DTO types upward.
- Every `when` over a proto enum handles `*_UNSPECIFIED` and `UNRECOGNIZED` explicitly, mapping them to the domain default.
- Apply `distinctUntilChanged()` on observed flows after mapping.
- Normalize input before persisting (trim, canonical case, e.g. `Locale.forLanguageTag(tag).toLanguageTag()`).

## Local data sources (Proto DataStore)

- One `DataStore<XxxPreferences>` per feature, provided in the feature's `di` module via `Context.dataStore(fileName, serializer)`.
- The data source interface exposes `observeXxx(): Flow<T>` and `suspend fun setXxx(value)`; nothing else.
- Writes use `updateData { it.copy { field = value } }` (Kotlin proto DSL) or `toBuilder()`, never replace the whole message, so unrelated fields survive.
- Serializer: `object XxxSerializer : Serializer<XxxPreferences>`, wrap `InvalidProtocolBufferException` in `CorruptionException`.

## Remote data sources

- REST shares one OkHttp `ConnectionPool` and `Dispatcher` across `@UnauthenticatedOkHttpClient` and `@AuthenticatedOkHttpClient` (derived via `baseClient.newBuilder()`). Split endpoints with different auth policies into dedicated Retrofit interfaces (e.g., `PaymentApi` vs `PublicPaymentApi`, `AuthApi`). In DI, wrap each interface with `RestClientFactory.create(retrofit, XxxApi::class.java)` (`RestClient<A>`), passing `@AuthenticatedRetrofit` or `@UnauthenticatedRetrofit` so `RestClientFactory` stays free of auth dependencies and avoids Hilt cycles. Remote data sources hold only the scoped `RestClient<A>` (never the raw Retrofit interface) and call `execute`, `executeForResponse`, `executeNoContent`, or `executeRaw`. `RestClient` already handles IO offloading, success/error envelopes (`ApiResponseBody`), empty bodies, and `ApiException`; do not re-implement that logic.
- Retrofit API interfaces return typed `Response<ApiResponseBody.Success<Dto>>` (or `Response<Unit>` for no-content endpoints and `Response<ResponseBody>` for non-envelope raw endpoints); Retrofit's `kotlinx.serialization` converter handles success decoding.
- DTOs are `@Serializable` data classes under `remote/dto/` (request bodies under `remote/payloads/`), with `@SerialName` when the JSON key differs from the Kotlin name.
- Never catch `CancellationException`; if you must catch `Exception`, call `currentCoroutineContext().ensureActive()` first (see `RestClientImpl`).
- gRPC uses a single shared `ManagedChannel` (with `GrpcAcceptLanguageInterceptor` only). In DI, wrap stubs with `AuthenticatedGrpcClientFactory.create(stub)` (`AuthenticatedGrpcClient<S>`) for authenticated RPCs and `UnauthenticatedGrpcClientFactory.create(stub)` (`UnauthenticatedGrpcClient<S>`) for public endpoints and auth services (avoiding Hilt cycles). Remote data sources hold only the scoped client (never the raw stub) and call `execute { stub -> ... }` or `executeStream { stub -> ... }`.

## DI

- `@Module @InstallIn(SingletonComponent::class) abstract class <Feature>DataModule` with `@Binds @Singleton` for each interface, and a `companion object` for `@Provides`.
- Bind data-layer singletons here, not in `app/di/AppModule`.

## Tests

- Every repository, data source and serializer gets unit tests with `FakeDataStore` / `Fake<Feature>LocalDataSource`.
- Anything that needs a real file or `Context` goes to `src/androidTest` (see `SettingsDataStoreInstrumentedTest`).
