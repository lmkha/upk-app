package com.example.upk.home.ui.tutorial.opensettings

import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.home.ui.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class HomeOpenSettingsTutorialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var flowController: FakeTutorialFlowController

    @Before
    fun setUp() {
        flowController = FakeTutorialFlowController()
    }

    @Test
    fun `HomeOpenSettingsTutorialSegment id and stepCount match contract`() {
        assertEquals(TutorialSegmentId("home_open_settings"), HomeOpenSettingsTutorialSegment.id)
        assertEquals(HomeOpenSettingsTutorialStep.entries.size, HomeOpenSettingsTutorialSegment.stepCount)
    }

    @Test
    fun `initial state starts inactive when snapshot is Inactive`() {
        val viewModel = HomeOpenSettingsTutorialViewModel(flowController)

        val state = viewModel.uiState.value

        assertEquals(listOf(HomeOpenSettingsTutorialSegment.id), flowController.observedSegmentIds)
        assertNull(state.activeStep)
        assertNull(state.progress)
        assertFalse(state.canGoBack)
        assertFalse(state.isFinalStep)
    }

    @Test
    fun `observing snapshot updates activeStep, progress, flags, and OpenSettingsClicked calls next`() {
        val viewModel = HomeOpenSettingsTutorialViewModel(flowController)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(
                stepIndex = HomeOpenSettingsTutorialStep.OPEN_SETTINGS.ordinal,
                currentGlobalStep = 5,
                totalSteps = 5,
                canGoBack = true,
                isFinalStep = true,
            ),
        )
        val state = viewModel.uiState.value
        assertEquals(HomeOpenSettingsTutorialStep.OPEN_SETTINGS, state.activeStep)
        assertEquals(TutorialProgress(currentStep = 5, totalSteps = 5), state.progress)
        assertTrue(state.canGoBack)
        assertTrue(state.isFinalStep)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)
        assertEquals(listOf(HomeOpenSettingsTutorialSegment.id), flowController.nextIds)
    }

    @Test
    fun `Exiting snapshot clears activeStep, progress, and flags`() {
        flowController = FakeTutorialFlowController(
            TutorialSegmentSnapshot.Active(
                stepIndex = HomeOpenSettingsTutorialStep.OPEN_SETTINGS.ordinal,
                currentGlobalStep = 5,
                totalSteps = 5,
                canGoBack = true,
                isFinalStep = true,
            ),
        )
        val viewModel = HomeOpenSettingsTutorialViewModel(flowController)

        flowController.emitSnapshot(TutorialSegmentSnapshot.Exiting)

        val state = viewModel.uiState.value
        assertNull(state.activeStep)
        assertNull(state.progress)
        assertFalse(state.canGoBack)
        assertFalse(state.isFinalStep)
    }

    @Test
    fun `OpenSettingsClicked is ignored when activeStep is null`() {
        val viewModel = HomeOpenSettingsTutorialViewModel(flowController)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.OpenSettingsClicked)

        assertTrue(flowController.nextIds.isEmpty())
    }

    @Test
    fun `navigation intents forward directly to flowController`() {
        val viewModel = HomeOpenSettingsTutorialViewModel(flowController)

        viewModel.onIntent(HomeOpenSettingsTutorialIntent.NextClicked)
        viewModel.onIntent(HomeOpenSettingsTutorialIntent.PreviousClicked)
        viewModel.onIntent(HomeOpenSettingsTutorialIntent.SkipClicked)
        viewModel.onIntent(HomeOpenSettingsTutorialIntent.ExitAnimationFinished)

        assertEquals(listOf(HomeOpenSettingsTutorialSegment.id), flowController.nextIds)
        assertEquals(listOf(HomeOpenSettingsTutorialSegment.id), flowController.previousIds)
        assertEquals(listOf(HomeOpenSettingsTutorialSegment.id), flowController.skipIds)
        assertEquals(listOf(HomeOpenSettingsTutorialSegment.id), flowController.exitFinishedIds)
    }
}
