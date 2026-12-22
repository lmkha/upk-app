package com.example.upk.payment.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class CreatePaymentBindingDto(
    val customerId: String,
    val clientSecret: String,
    val ephemeralKeySecret: String,
)
