package com.example.upk.core.data.remote.grpc

import io.grpc.CallOptions
import io.grpc.stub.AbstractStub

internal val SKIP_AUTH_CALL_OPTION: CallOptions.Key<Boolean> = CallOptions.Key.createWithDefault("upk-skip-auth", false)

/**
 * Returns a copy of this stub whose outgoing RPC calls bypass `GrpcAuthInterceptor` bearer-token
 * attachment while keeping the underlying channel and other interceptors intact.
 *
 * Pair public calls with [UnauthenticatedGrpcApiClient] so `UNAUTHENTICATED` responses never
 * trigger a token refresh.
 */
fun <S : AbstractStub<S>> S.withoutAuth(): S = withOption(SKIP_AUTH_CALL_OPTION, true)
