package com.example.upk.payment.data.repository

import com.example.upk.core.common.network.ApiException
import com.example.upk.payment.data.remote.CreatePaymentBindingDto
import com.example.upk.payment.data.remote.PaymentProviderDto
import com.example.upk.payment.domain.models.CreatePaymentBindingModel
import com.example.upk.payment.domain.models.PaymentProviderModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PaymentRepositoryImplTest {

    // ---------- createBinding ----------

    @Test
    fun `createBinding maps remote dto to domain model`() = runBlocking {
        val remote = FakePaymentRemoteDataSource(
            createBindingResult = Result.success(
                CreatePaymentBindingDto(
                    customerId = "cus_123",
                    clientSecret = "pi_secret_123",
                    ephemeralKeySecret = "ek_secret_123",
                ),
            ),
        )
        val repository = PaymentRepositoryImpl(remote)

        val result = repository.createBinding()

        assertEquals(
            CreatePaymentBindingModel(
                customerId = "cus_123",
                clientSecret = "pi_secret_123",
                ephemeralKeySecret = "ek_secret_123",
            ),
            result.getOrThrow(),
        )
        assertEquals(1, remote.createBindingCallCount)
    }

    @Test
    fun `createBinding propagates remote failure`() = runBlocking {
        val error = ApiException(code = "UNAVAILABLE", message = "Service unavailable")
        val remote = FakePaymentRemoteDataSource(
            createBindingResult = Result.failure(error),
        )
        val repository = PaymentRepositoryImpl(remote)

        val result = repository.createBinding()

        assertSame(error, result.exceptionOrNull())
        assertEquals(1, remote.createBindingCallCount)
    }

    // ---------- getAvailablePaymentProviders ----------

    @Test
    fun `getAvailablePaymentProviders maps remote dtos to domain models`() = runBlocking {
        val remote = FakePaymentRemoteDataSource(
            providersResult = Result.success(
                listOf(
                    PaymentProviderDto(
                        id = "prov_1",
                        name = "Stripe",
                        code = "STRIPE",
                        logo = "https://example.com/stripe.png",
                        priority = 1,
                        isDefault = true,
                        description = "Credit and debit cards",
                        status = "ACTIVE",
                    ),
                ),
            ),
        )
        val repository = PaymentRepositoryImpl(remote)

        val result = repository.getAvailablePaymentProviders()

        assertEquals(
            listOf(
                PaymentProviderModel(
                    id = "prov_1",
                    name = "Stripe",
                    code = "STRIPE",
                    logo = "https://example.com/stripe.png",
                    priority = 1,
                    isDefault = true,
                    description = "Credit and debit cards",
                    status = "ACTIVE",
                ),
            ),
            result.getOrThrow(),
        )
        assertEquals(1, remote.getAvailablePaymentProvidersCallCount)
    }

    @Test
    fun `getAvailablePaymentProviders propagates remote failure`() = runBlocking {
        val error = ApiException(code = "INTERNAL", message = "Server error")
        val remote = FakePaymentRemoteDataSource(
            providersResult = Result.failure(error),
        )
        val repository = PaymentRepositoryImpl(remote)

        val result = repository.getAvailablePaymentProviders()

        assertSame(error, result.exceptionOrNull())
        assertEquals(1, remote.getAvailablePaymentProvidersCallCount)
    }
}
