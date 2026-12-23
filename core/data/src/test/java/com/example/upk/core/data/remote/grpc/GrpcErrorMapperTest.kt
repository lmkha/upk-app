package com.example.upk.core.data.remote.grpc

import com.example.upk.core.common.network.FieldError
import com.google.protobuf.Any as ProtoAny
import com.google.protobuf.ByteString
import com.google.protobuf.MessageLite
import com.google.rpc.BadRequest
import com.google.rpc.ErrorInfo
import com.google.rpc.LocalizedMessage
import com.google.rpc.Status as RpcStatus
import io.grpc.Metadata
import io.grpc.Status as GrpcStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GrpcErrorMapperTest {

    // ---------- Rich Error Model ----------

    @Test
    fun `maps ErrorInfo BadRequest and LocalizedMessage from binary trailer`() {
        val errorInfo = ErrorInfo.newBuilder()
            .setReason("VALIDATION_FAILED")
            .setDomain("upk.example.com")
            .build()
        val badRequest = BadRequest.newBuilder()
            .addFieldViolations(
                BadRequest.FieldViolation.newBuilder()
                    .setField("email")
                    .setDescription("must be a valid email"),
            )
            .addFieldViolations(
                BadRequest.FieldViolation.newBuilder()
                    .setField("name")
                    .setDescription("fallback description")
                    .setLocalizedMessage(
                        LocalizedMessage.newBuilder()
                            .setLocale("vi-VN")
                            .setMessage("Tên không được để trống"),
                    ),
            )
            .build()
        val localized = LocalizedMessage.newBuilder()
            .setLocale("vi-VN")
            .setMessage("Dữ liệu không hợp lệ")
            .build()
        val rpcStatus = RpcStatus.newBuilder()
            .setCode(GrpcStatus.Code.INVALID_ARGUMENT.value())
            .setMessage("developer message")
            .addDetails(anyOf("type.googleapis.com/google.rpc.ErrorInfo", errorInfo))
            .addDetails(anyOf("type.googleapis.com/google.rpc.BadRequest", badRequest))
            .addDetails(anyOf("type.googleapis.com/google.rpc.LocalizedMessage", localized))
            .build()
        val exception = GrpcStatus.INVALID_ARGUMENT
            .withDescription("transport description")
            .asException(trailersWith(rpcStatus))

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("VALIDATION_FAILED", mapped.code)
        assertEquals("Dữ liệu không hợp lệ", mapped.message)
        assertEquals(
            listOf(
                FieldError(field = "email", message = "must be a valid email"),
                FieldError(field = "name", message = "Tên không được để trống"),
            ),
            mapped.fieldErrors,
        )
    }

    @Test
    fun `prefers google rpc Status message over grpc Status description when no LocalizedMessage`() {
        val rpcStatus = RpcStatus.newBuilder()
            .setCode(GrpcStatus.Code.FAILED_PRECONDITION.value())
            .setMessage("rpc status message")
            .build()
        val exception = GrpcStatus.FAILED_PRECONDITION
            .withDescription("grpc description")
            .asRuntimeException(trailersWith(rpcStatus))

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("FAILED_PRECONDITION", mapped.code)
        assertEquals("rpc status message", mapped.message)
        assertTrue(mapped.fieldErrors.isEmpty())
    }

    @Test
    fun `aggregates field violations across multiple BadRequest details`() {
        val first = BadRequest.newBuilder()
            .addFieldViolations(
                BadRequest.FieldViolation.newBuilder()
                    .setField("firstName")
                    .setDescription("required"),
            )
            .build()
        val second = BadRequest.newBuilder()
            .addFieldViolations(
                BadRequest.FieldViolation.newBuilder()
                    .setField("phone")
                    .setDescription("invalid"),
            )
            .build()
        val rpcStatus = RpcStatus.newBuilder()
            .addDetails(anyOf("type.googleapis.com/google.rpc.BadRequest", first))
            .addDetails(anyOf("type.googleapis.com/google.rpc.BadRequest", second))
            .build()
        val exception = GrpcStatus.INVALID_ARGUMENT.asException(trailersWith(rpcStatus))

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals(
            listOf(
                FieldError(field = "firstName", message = "required"),
                FieldError(field = "phone", message = "invalid"),
            ),
            mapped.fieldErrors,
        )
    }

    @Test
    fun `ignores unknown type urls and accepts custom prefixes`() {
        val errorInfo = ErrorInfo.newBuilder()
            .setReason("QUOTA_EXCEEDED")
            .build()
        val unknown = ProtoAny.newBuilder()
            .setTypeUrl("type.googleapis.com/google.rpc.DebugInfo")
            .setValue(ByteString.copyFromUtf8("ignored"))
            .build()
        val rpcStatus = RpcStatus.newBuilder()
            .addDetails(unknown)
            .addDetails(anyOf("custom.example/google.rpc.ErrorInfo", errorInfo))
            .build()
        val exception = GrpcStatus.RESOURCE_EXHAUSTED.asException(trailersWith(rpcStatus))

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("QUOTA_EXCEEDED", mapped.code)
        assertNull(mapped.message)
        assertTrue(mapped.fieldErrors.isEmpty())
    }

    @Test
    fun `skips malformed detail bytes without losing valid sibling details`() {
        val corruptErrorInfo = ProtoAny.newBuilder()
            .setTypeUrl("type.googleapis.com/google.rpc.ErrorInfo")
            .setValue(ByteString.copyFrom(byteArrayOf(0x0A, 0x7F)))
            .build()
        val validLocalized = LocalizedMessage.newBuilder()
            .setLocale("en-US")
            .setMessage("Still decoded")
            .build()
        val rpcStatus = RpcStatus.newBuilder()
            .addDetails(corruptErrorInfo)
            .addDetails(anyOf("type.googleapis.com/google.rpc.LocalizedMessage", validLocalized))
            .build()
        val exception = GrpcStatus.INTERNAL.asException(trailersWith(rpcStatus))

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("INTERNAL", mapped.code)
        assertEquals("Still decoded", mapped.message)
    }

    // ---------- Fallback handling ----------

    @Test
    fun `falls back to status code name and description when trailer is missing`() {
        val exception = GrpcStatus.PERMISSION_DENIED
            .withDescription("Access denied")
            .asException()

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("PERMISSION_DENIED", mapped.code)
        assertEquals("Access denied", mapped.message)
        assertTrue(mapped.fieldErrors.isEmpty())
    }

    @Test
    fun `falls back with null message when description and trailer are absent`() {
        val exception = GrpcStatus.UNAVAILABLE.asRuntimeException()

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("UNAVAILABLE", mapped.code)
        assertNull(mapped.message)
        assertTrue(mapped.fieldErrors.isEmpty())
    }

    @Test
    fun `falls back cleanly when binary trailer bytes are malformed`() {
        val trailers = Metadata().apply {
            put(GrpcErrorMapper.STATUS_DETAILS_KEY, byteArrayOf(0x0A, 0x7F))
        }
        val exception = GrpcStatus.DEADLINE_EXCEEDED
            .withDescription("Timed out")
            .asException(trailers)

        val mapped = GrpcErrorMapper.map(exception)

        assertEquals("DEADLINE_EXCEEDED", mapped.code)
        assertEquals("Timed out", mapped.message)
        assertTrue(mapped.fieldErrors.isEmpty())
    }

    // ---------- mapOrNull ----------

    @Test
    fun `mapOrNull maps StatusException to ApiException`() {
        val exception = GrpcStatus.NOT_FOUND
            .withDescription("Missing resource")
            .asException()

        val mapped = GrpcErrorMapper.mapOrNull(exception)

        assertEquals("NOT_FOUND", mapped?.code)
        assertEquals("Missing resource", mapped?.message)
    }

    @Test
    fun `mapOrNull maps StatusRuntimeException to ApiException`() {
        val exception = GrpcStatus.UNAVAILABLE
            .withDescription("Service unavailable")
            .asRuntimeException()

        val mapped = GrpcErrorMapper.mapOrNull(exception)

        assertEquals("UNAVAILABLE", mapped?.code)
        assertEquals("Service unavailable", mapped?.message)
    }

    @Test
    fun `mapOrNull returns null for non gRPC throwable`() {
        val mapped = GrpcErrorMapper.mapOrNull(IOException("network error"))

        assertNull(mapped)
    }

    private fun anyOf(typeUrl: String, message: MessageLite): ProtoAny =
        ProtoAny.newBuilder()
            .setTypeUrl(typeUrl)
            .setValue(message.toByteString())
            .build()

    private fun trailersWith(rpcStatus: RpcStatus): Metadata =
        Metadata().apply {
            put(GrpcErrorMapper.STATUS_DETAILS_KEY, rpcStatus.toByteArray())
        }
}
