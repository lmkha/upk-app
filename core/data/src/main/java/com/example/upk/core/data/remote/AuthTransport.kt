package com.example.upk.core.data.remote

/**
 * Identifies which network transport triggered an access-token refresh so implementations can
 * route the refresh request to the matching endpoint while sharing one coordination lock.
 */
enum class AuthTransport {
    REST,
    GRPC,
}
