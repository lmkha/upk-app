package com.example.upk.payment.data.remote.rest

import com.example.upk.payment.data.remote.CreateBindingDefaults
import kotlinx.serialization.Serializable

@Serializable
data class CreateBindingRequest(
    val method: String = CreateBindingDefaults.METHOD,
    val userId: String = CreateBindingDefaults.USER_ID,
    val email: String = CreateBindingDefaults.EMAIL,
    val bindingType: String = CreateBindingDefaults.BINDING_TYPE,
    val bindingMode: String = CreateBindingDefaults.BINDING_MODE,
    val deviceType: String = CreateBindingDefaults.DEVICE_TYPE,
    val isDefault: Boolean = CreateBindingDefaults.IS_DEFAULT,
)
