package com.example.upk.core.data.remote.grpc

import io.grpc.CallOptions
import io.grpc.Channel
import io.grpc.ClientCall
import io.grpc.ClientInterceptor
import io.grpc.ClientInterceptors
import io.grpc.ForwardingClientCall
import io.grpc.ManagedChannel
import io.grpc.Metadata
import io.grpc.MethodDescriptor
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.ServerInterceptors
import io.grpc.ServerServiceDefinition
import io.grpc.inprocess.InProcessChannelBuilder
import io.grpc.inprocess.InProcessServerBuilder
import io.grpc.stub.ClientCalls
import io.grpc.stub.ServerCalls
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicReference

/**
 * Helpers to exercise gRPC [ClientInterceptor] instances over an in-process transport without
 * opening any network socket.
 */
object GrpcTestSupport {

    private const val SERVICE_NAME = "upk.test.EchoService"

    private val ECHO_METHOD: MethodDescriptor<String, String> =
        MethodDescriptor.newBuilder<String, String>()
            .setType(MethodDescriptor.MethodType.UNARY)
            .setFullMethodName(MethodDescriptor.generateFullMethodName(SERVICE_NAME, "Echo"))
            .setRequestMarshaller(StringMarshaller)
            .setResponseMarshaller(StringMarshaller)
            .build()

    fun withEchoServer(
        block: (managedChannel: ManagedChannel, callEchoOn: (Channel) -> Metadata) -> Unit,
    ) {
        val capturedHeaders = AtomicReference<Metadata>()
        val serverName = InProcessServerBuilder.generateName()

        val captureInterceptor = object : ServerInterceptor {
            override fun <ReqT, RespT> interceptCall(
                call: ServerCall<ReqT, RespT>,
                headers: Metadata,
                next: ServerCallHandler<ReqT, RespT>,
            ): ServerCall.Listener<ReqT> {
                val snapshot = Metadata().apply { merge(headers) }
                capturedHeaders.set(snapshot)
                return next.startCall(call, headers)
            }
        }

        val service = ServerServiceDefinition.builder(SERVICE_NAME)
            .addMethod(
                ECHO_METHOD,
                ServerCalls.asyncUnaryCall { _, responseObserver ->
                    responseObserver.onNext("pong")
                    responseObserver.onCompleted()
                },
            )
            .build()

        val server = InProcessServerBuilder.forName(serverName)
            .directExecutor()
            .addService(ServerInterceptors.intercept(service, captureInterceptor))
            .build()
            .start()

        val baseChannel = InProcessChannelBuilder.forName(serverName)
            .directExecutor()
            .build()

        try {
            block(baseChannel) { channel ->
                capturedHeaders.set(null)
                ClientCalls.blockingUnaryCall(channel, ECHO_METHOD, CallOptions.DEFAULT, "ping")
                checkNotNull(capturedHeaders.get()) { "Server interceptor was not reached" }
            }
        } finally {
            baseChannel.shutdownNow()
            server.shutdownNow()
        }
    }

    fun executeThrough(
        interceptor: ClientInterceptor,
        initialHeaders: Metadata = Metadata(),
    ): Metadata {
        val attachInitialHeaders = object : ClientInterceptor {
            override fun <ReqT, RespT> interceptCall(
                method: MethodDescriptor<ReqT, RespT>,
                callOptions: CallOptions,
                next: Channel,
            ): ClientCall<ReqT, RespT> {
                val delegate = next.newCall(method, callOptions)
                return object : ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(delegate) {
                    override fun start(responseListener: Listener<RespT>, headers: Metadata) {
                        headers.merge(initialHeaders)
                        super.start(responseListener, headers)
                    }
                }
            }
        }

        var captured: Metadata? = null
        withEchoServer { baseChannel, callEchoOn ->
            // In gRPC, the last interceptor in the argument list runs first on outgoing calls, so
            // attachInitialHeaders populates metadata before the interceptor under test sees it.
            val interceptedChannel = ClientInterceptors.intercept(
                baseChannel,
                interceptor,
                attachInitialHeaders,
            )
            captured = callEchoOn(interceptedChannel)
        }
        return checkNotNull(captured) { "Server interceptor was not reached" }
    }

    private object StringMarshaller : MethodDescriptor.Marshaller<String> {
        override fun stream(value: String): InputStream =
            ByteArrayInputStream(value.toByteArray(Charsets.UTF_8))

        override fun parse(stream: InputStream): String =
            stream.readBytes().toString(Charsets.UTF_8)
    }
}
