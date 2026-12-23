package com.example.upk.core.data.remote.grpc

import com.example.upk.core.common.network.ApiException
import com.example.upk.core.common.network.FieldError
import com.google.protobuf.ByteString
import com.google.protobuf.InvalidProtocolBufferException
import com.google.rpc.BadRequest
import com.google.rpc.ErrorInfo
import com.google.rpc.LocalizedMessage
import com.google.rpc.Status as RpcStatus
import io.grpc.Metadata
import io.grpc.Status as GrpcStatus
import io.grpc.StatusException
import io.grpc.StatusRuntimeException

/**
 * Maps gRPC failures to [ApiException] using the Google Rich Error Model carried in the
 * `grpc-status-details-bin` binary trailer, falling back to `io.grpc.Status.Code.name` and
 * `io.grpc.Status.description` when structured details are absent or malformed.
 */
internal object GrpcErrorMapper {

    internal val STATUS_DETAILS_KEY: Metadata.Key<ByteArray> = Metadata.Key.of(
        "grpc-status-details-bin",
        Metadata.BINARY_BYTE_MARSHALLER,
    )

    private const val TYPE_ERROR_INFO = "google.rpc.ErrorInfo"
    private const val TYPE_BAD_REQUEST = "google.rpc.BadRequest"
    private const val TYPE_LOCALIZED_MESSAGE = "google.rpc.LocalizedMessage"

    fun map(exception: StatusException): ApiException = map(exception.status, exception.trailers)

    fun map(exception: StatusRuntimeException): ApiException = map(exception.status, exception.trailers)

    fun mapOrNull(throwable: Throwable): ApiException? = when (throwable) {
        is StatusException -> map(throwable)
        is StatusRuntimeException -> map(throwable)
        else -> null
    }

    fun map(status: GrpcStatus, trailers: Metadata?): ApiException {
        val rpcStatus = parseRpcStatus(trailers)

        var errorCode: String? = null
        var localizedMessage: String? = null
        val fieldErrors = mutableListOf<FieldError>()

        rpcStatus?.detailsList?.forEach { detail ->
            when (detail.typeUrl.substringAfterLast('/')) {
                TYPE_ERROR_INFO -> {
                    val info = parseDetail(detail.value) { ErrorInfo.parseFrom(it) }
                    if (errorCode == null) {
                        errorCode = info?.reason?.takeIf { it.isNotBlank() }
                    }
                }

                TYPE_LOCALIZED_MESSAGE -> {
                    val message = parseDetail(detail.value) { LocalizedMessage.parseFrom(it) }
                    if (localizedMessage == null) {
                        localizedMessage = message?.message?.takeIf { it.isNotBlank() }
                    }
                }

                TYPE_BAD_REQUEST -> {
                    val badRequest = parseDetail(detail.value) { BadRequest.parseFrom(it) }
                    badRequest?.fieldViolationsList?.forEach { violation ->
                        val violationMessage = if (violation.hasLocalizedMessage()) {
                            violation.localizedMessage.message.takeIf { it.isNotBlank() }
                        } else {
                            null
                        } ?: violation.description.takeIf { it.isNotBlank() }

                        fieldErrors += FieldError(
                            field = violation.field.takeIf { it.isNotBlank() },
                            message = violationMessage,
                        )
                    }
                }
            }
        }

        val resolvedCode = errorCode ?: status.code.name
        val resolvedMessage = localizedMessage
            ?: rpcStatus?.message?.takeIf { it.isNotBlank() }
            ?: status.description?.takeIf { it.isNotBlank() }

        return ApiException(
            code = resolvedCode,
            message = resolvedMessage,
            fieldErrors = fieldErrors,
        )
    }

    private fun parseRpcStatus(trailers: Metadata?): RpcStatus? {
        val bytes = trailers?.get(STATUS_DETAILS_KEY) ?: return null
        return try {
            RpcStatus.parseFrom(bytes)
        } catch (_: InvalidProtocolBufferException) {
            null
        }
    }

    private inline fun <T> parseDetail(
        bytes: ByteString,
        parser: (ByteString) -> T,
    ): T? {
        return try {
            parser(bytes)
        } catch (_: InvalidProtocolBufferException) {
            null
        }
    }
}
