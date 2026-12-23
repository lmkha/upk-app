package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scoped REST client that owns an unauthenticated Retrofit proxy for service interface [A] so
 * callers never hold the raw API directly. Calls never attach bearer headers and never trigger
 * token refresh, making this safe for auth endpoints (such as `AuthApi.refreshToken`) without
 * creating Hilt dependency cycles.
 */
interface UnauthenticatedRestClient<A : Any> : RestCallScope<A>

/**
 * Creates [UnauthenticatedRestClient] instances without depending on `@AuthenticatedRetrofit`,
 * `AuthInterceptor`, `TokenAuthenticator`, or `TokenProvider`, preventing circular Hilt
 * dependencies for auth services.
 */
@Singleton
class UnauthenticatedRestClientFactory @Inject constructor(
    @UnauthenticatedRetrofit private val unauthenticatedRetrofit: Retrofit,
    json: Json,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) {
    private val runner = RestCallRunner(
        json = json,
        ioDispatcher = ioDispatcher,
    )

    fun <A : Any> create(serviceClass: Class<A>): UnauthenticatedRestClient<A> =
        UnauthenticatedRestClientImpl(
            scope = RestCallScopeImpl(
                api = unauthenticatedRetrofit.create(serviceClass),
                runner = runner,
            ),
        )
}

internal class UnauthenticatedRestClientImpl<A : Any>(
    scope: RestCallScope<A>,
) : UnauthenticatedRestClient<A>, RestCallScope<A> by scope
