package com.example.upk.payment.data.remote

/**
 * Shared default request values for binding creation so REST and gRPC transports send identical
 * payloads without cross-depending on each other.
 */
internal object CreateBindingDefaults {
    const val METHOD = "Stripe"
    const val USER_ID = "38b500b3-ac5a-4bf1-bc36-402a066c0490"
    const val EMAIL = "lmkha0201@gmail.com"
    const val BINDING_TYPE = "CARD"
    const val BINDING_MODE = "BIND"
    const val DEVICE_TYPE = "MOBILE"
    const val IS_DEFAULT = false
}
