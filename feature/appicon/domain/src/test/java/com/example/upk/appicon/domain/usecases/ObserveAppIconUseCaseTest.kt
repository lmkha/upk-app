package com.example.upk.appicon.domain.usecases

import com.example.upk.appicon.domain.FakeAppIconStateRepository
import com.example.upk.appicon.domain.models.AppIconVariant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ObserveAppIconUseCaseTest {

    private lateinit var repository: FakeAppIconStateRepository
    private lateinit var observeAppIcon: ObserveAppIconUseCase

    @Before
    fun setUp() {
        repository = FakeAppIconStateRepository()
        observeAppIcon = ObserveAppIconUseCase(repository)
    }

    @Test
    fun `invoke emits current icon from repository`() = runBlocking {
        repository.currentIcon.value = AppIconVariant.LUNAR_NEW_YEAR_ALT

        val result = observeAppIcon().first()

        assertEquals(AppIconVariant.LUNAR_NEW_YEAR_ALT, result)
    }

    @Test
    fun `invoke reflects subsequent icon updates from repository`() = runBlocking {
        assertEquals(AppIconVariant.DEFAULT, observeAppIcon().first())

        repository.currentIcon.value = AppIconVariant.CHRISTMAS

        assertEquals(AppIconVariant.CHRISTMAS, observeAppIcon().first())
    }

    @Test
    fun `invoke calls repository once per invocation`() = runBlocking {
        observeAppIcon().first()

        assertEquals(1, repository.observeCallCount)
    }

    @Test
    fun `invoke propagates exception from repository flow`() = runBlocking {
        val error = IllegalStateException("icon state unavailable")
        repository.observeError = error

        try {
            observeAppIcon().first()
            fail("Expected exception to be propagated")
        } catch (thrown: IllegalStateException) {
            assertSame(error, thrown)
        }
    }
}
