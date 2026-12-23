package com.example.upk.core.data.remote.grpc.interceptor

import com.example.upk.core.data.remote.TokenProvider
import com.example.upk.core.data.remote.grpc.SKIP_AUTH_CALL_OPTION
import io.grpc.CallOptions
import io.grpc.Channel
import io.grpc.ClientCall
import io.grpc.ClientInterceptor
import io.grpc.ForwardingClientCall
import io.grpc.Metadata
import io.grpc.MethodDescriptor
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Attaches the current bearer access token to outgoing gRPC metadata on every RPC call so
 * refreshed tokens are picked up automatically on retries. Calls opted out via `withoutAuth()`
 * bypass bearer-token attachment.
 */
@Singleton
class GrpcAuthInterceptor @Inject constructor(
    private val tokenProvider: TokenProvider,
) : ClientInterceptor {

    override fun <ReqT, RespT> interceptCall(
        method: MethodDescriptor<ReqT, RespT>,
        callOptions: CallOptions,
        next: Channel,
    ): ClientCall<ReqT, RespT> {
        if (callOptions.getOption(SKIP_AUTH_CALL_OPTION) == true) {
            return next.newCall(method, callOptions)
        }
        val delegate = next.newCall(method, callOptions)
        return object : ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(delegate) {
            override fun start(responseListener: Listener<RespT>, headers: Metadata) {
                val token = tokenProvider.getAccessToken()
                if (!token.isNullOrEmpty()) {
                    headers.discardAll(AUTHORIZATION_KEY)
                    headers.put(AUTHORIZATION_KEY, "Bearer $token")
                }
                super.start(responseListener, headers)
            }
        }
    }

    internal companion object {
        val AUTHORIZATION_KEY: Metadata.Key<String> = Metadata.Key.of(
            "authorization",
            Metadata.ASCII_STRING_MARSHALLER,
        )
    }
}
