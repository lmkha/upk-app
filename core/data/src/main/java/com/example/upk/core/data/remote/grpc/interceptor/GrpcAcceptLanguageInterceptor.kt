package com.example.upk.core.data.remote.grpc.interceptor

import com.example.upk.core.data.remote.AppLanguageProvider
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
 * Attaches the current app language tag to outgoing gRPC metadata on every RPC call.
 */
@Singleton
class GrpcAcceptLanguageInterceptor @Inject constructor(
    private val appLanguageProvider: AppLanguageProvider,
) : ClientInterceptor {

    override fun <ReqT, RespT> interceptCall(
        method: MethodDescriptor<ReqT, RespT>,
        callOptions: CallOptions,
        next: Channel,
    ): ClientCall<ReqT, RespT> {
        val delegate = next.newCall(method, callOptions)
        return object : ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(delegate) {
            override fun start(responseListener: Listener<RespT>, headers: Metadata) {
                val languageTag = appLanguageProvider.getLanguageTag()
                if (languageTag.isNotBlank()) {
                    headers.discardAll(ACCEPT_LANGUAGE_KEY)
                    headers.put(ACCEPT_LANGUAGE_KEY, languageTag)
                }
                super.start(responseListener, headers)
            }
        }
    }

    internal companion object {
        val ACCEPT_LANGUAGE_KEY: Metadata.Key<String> = Metadata.Key.of(
            "accept-language",
            Metadata.ASCII_STRING_MARSHALLER,
        )
    }
}
