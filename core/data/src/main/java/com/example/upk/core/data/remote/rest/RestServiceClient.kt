package com.example.upk.core.data.remote.rest

import com.example.upk.core.common.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scoped REST client that owns both authenticated and unauthenticated Retrofit proxies for service
 * interface [A]. Because feature data sources hold only this client (never the raw Retrofit API
 * interface), callers cannot bypass error handling, IO offloading, or the chosen auth policy at
 * compile time.
 */
interface RestServiceClient<A : Any> {

    /**
     * Scope bound to `@AuthenticatedRetrofit` (attaches bearer tokens and refreshes on HTTP 401).
     */
    val authenticated: RestCallScope<A>

    /**
     * Scope bound to `@UnauthenticatedRetrofit` (omits bearer tokens and never refreshes on 401).
     */
    val unauthenticated: RestCallScope<A>
}

/**
 * Creates [RestServiceClient] instances backed by shared authenticated and unauthenticated
 * Retrofit stacks and a single [RestCallRunner].
 */
@Singleton
class RestServiceClientFactory @Inject constructor(
    @AuthenticatedRetrofit private val authenticatedRetrofit: Retrofit,
    @UnauthenticatedRetrofit private val unauthenticatedRetrofit: Retrofit,
    json: Json,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) {
    private val runner = RestCallRunner(
        json = json,
        ioDispatcher = ioDispatcher,
    )

    fun <A : Any> create(serviceClass: Class<A>): RestServiceClient<A> =
        RestServiceClientImpl(
            authenticatedApi = authenticatedRetrofit.create(serviceClass),
            unauthenticatedApi = unauthenticatedRetrofit.create(serviceClass),
            runner = runner,
        )
}

internal class RestServiceClientImpl<A : Any>(
    authenticatedApi: A,
    unauthenticatedApi: A,
    runner: RestCallRunner,
) : RestServiceClient<A> {

    override val authenticated: RestCallScope<A> = RestCallScopeImpl(authenticatedApi, runner)
    override val unauthenticated: RestCallScope<A> = RestCallScopeImpl(unauthenticatedApi, runner)
}
