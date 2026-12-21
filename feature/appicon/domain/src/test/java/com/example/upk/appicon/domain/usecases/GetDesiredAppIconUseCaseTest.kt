package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.FakeAppIconConfigRepository
import com.example.upk.appicon.domain.models.AppIconVariant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class GetDesiredAppIconUseCaseTest {

    private lateinit var repository: FakeAppIconConfigRepository
    private lateinit var getDesiredAppIcon: GetDesiredAppIconUseCase

    @Before
    fun setUp() {
        repository = FakeAppIconConfigRepository()
        getDesiredAppIcon = GetDesiredAppIconUseCase(repository)
    }

    @Test
    fun `invoke returns desired icon from repository`() = runBlocking {
        repository.desiredIcon = AppIconVariant.CHRISTMAS

        val result = getDesiredAppIcon()

        assertEquals(AppIconVariant.CHRISTMAS, result)
    }

    @Test
    fun `invoke calls repository exactly once`() = runBlocking {
        getDesiredAppIcon()

        assertEquals(1, repository.refreshCallCount)
    }

    @Test
    fun `invoke propagates exception from repository`() = runBlocking {
        val error = IllegalStateException("remote config unavailable")
        repository.refreshError = error

        try {
            getDesiredAppIcon()
            fail("Expected exception to be propagated")
        } catch (thrown: IllegalStateException) {
            assertSame(error, thrown)
        }
    }
}
