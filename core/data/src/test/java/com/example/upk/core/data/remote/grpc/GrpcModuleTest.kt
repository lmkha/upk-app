package com.example.upk.core.data.remote.grpc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GrpcModuleTest {

    // ---------- TLS policy ----------

    @Test
    fun `allows plaintext in debug when GRPC_USE_TLS is false`() {
        val config = GrpcModule.resolveChannelConfig(
            host = "10.0.2.2",
            rawPort = "50051",
            rawUseTls = "false",
            isDebug = true,
        )

        assertEquals("10.0.2.2", config.host)
        assertEquals(50051, config.port)
        assertFalse(config.useTransportSecurity)
    }

    @Test
    fun `allows plaintext in debug case-insensitively`() {
        val config = GrpcModule.resolveChannelConfig(
            host = "localhost",
            rawPort = "50051",
            rawUseTls = "FALSE",
            isDebug = true,
        )

        assertFalse(config.useTransportSecurity)
    }

    @Test
    fun `enforces TLS in debug when GRPC_USE_TLS is true`() {
        val config = GrpcModule.resolveChannelConfig(
            host = "dev-grpc.example.com",
            rawPort = "443",
            rawUseTls = "true",
            isDebug = true,
        )

        assertTrue(config.useTransportSecurity)
    }

    @Test
    fun `defaults safely to TLS in debug when GRPC_USE_TLS is malformed or blank`() {
        val malformed = GrpcModule.resolveChannelConfig(
            host = "dev-grpc.example.com",
            rawPort = "443",
            rawUseTls = "maybe",
            isDebug = true,
        )
        val blank = GrpcModule.resolveChannelConfig(
            host = "dev-grpc.example.com",
            rawPort = "443",
            rawUseTls = "",
            isDebug = true,
        )

        assertTrue(malformed.useTransportSecurity)
        assertTrue(blank.useTransportSecurity)
    }

    @Test
    fun `always enforces TLS in release even when GRPC_USE_TLS is false`() {
        val config = GrpcModule.resolveChannelConfig(
            host = "grpc.example.com",
            rawPort = "443",
            rawUseTls = "false",
            isDebug = false,
        )

        assertTrue(config.useTransportSecurity)
    }

    // ---------- Validation ----------

    @Test
    fun `trims whitespace around host and port`() {
        val config = GrpcModule.resolveChannelConfig(
            host = "  grpc.example.com  ",
            rawPort = "  443 ",
            rawUseTls = " true ",
            isDebug = false,
        )

        assertEquals("grpc.example.com", config.host)
        assertEquals(443, config.port)
    }

    @Test
    fun `rejects blank host`() {
        assertThrows(IllegalArgumentException::class.java) {
            GrpcModule.resolveChannelConfig(
                host = "   ",
                rawPort = "443",
                rawUseTls = "true",
                isDebug = false,
            )
        }
    }

    @Test
    fun `rejects non numeric or out of range port`() {
        assertThrows(IllegalArgumentException::class.java) {
            GrpcModule.resolveChannelConfig("grpc.example.com", "abc", "true", false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GrpcModule.resolveChannelConfig("grpc.example.com", "0", "true", false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GrpcModule.resolveChannelConfig("grpc.example.com", "65536", "true", false)
        }
    }
}
