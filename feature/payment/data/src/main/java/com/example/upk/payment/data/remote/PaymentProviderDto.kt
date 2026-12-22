package com.example.upk.payment.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class PaymentProviderDto(
    val id: String,
    val name: String,
    val code: String,
    val logo: String,
    val priority: Int,
    val isDefault: Boolean,
    val description: String,
    val status: String,
)
