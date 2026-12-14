package com.example.upk.settings.ui.tutorial

import com.example.upk.core.domain.tutorial.TutorialSegmentId
import com.example.upk.core.domain.tutorial.TutorialSegmentSnapshot
import com.example.upk.core.ui.tutorial.model.TutorialProgress
import com.example.upk.settings.domain.models.ThemeMode
import com.example.upk.settings.ui.MainDispatcherRule
import com.example.upk.settings.ui.SettingsIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SettingsTutorialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var flowController: FakeTutorialFlowController

    @Before
    fun setUp() {
        flowController = FakeTutorialFlowController()
    }

    @Test
    fun `SettingsTutorialSegment id and stepCount match contract`() {
        assertEquals(TutorialSegmentId("settings_appearance"), SettingsTutorialSegment.id)
        assertEquals(SettingsTutorialStep.entries.size, SettingsTutorialSegment.stepCount)
    }

    @Test
    fun `initial state starts inactive when snapshot is Inactive`() {
        val viewModel = SettingsTutorialViewModel(flowController)

        val state = viewModel.uiState.value

        assertEquals(listOf(SettingsTutorialSegment.id), flowController.observedSegmentIds)
        assertNull(state.activeStep)
        assertNull(state.progress)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
        assertFalse(state.sampleState.isLoading)
        assertFalse(state.canGoBack)
        assertFalse(state.isFinalStep)
    }

    @Test
    fun `sampleStateForStep returns deterministic sample theme and loaded state for every step`() {
        assertEquals(ThemeMode.SYSTEM, sampleStateForStep(SettingsTutorialStep.SELECT_DARK).themeMode)
        assertEquals(ThemeMode.DARK, sampleStateForStep(SettingsTutorialStep.SELECT_LIGHT).themeMode)
        assertEquals(ThemeMode.LIGHT, sampleStateForStep(SettingsTutorialStep.SELECT_SYSTEM).themeMode)
        assertEquals(ThemeMode.SYSTEM, sampleStateForStep(SettingsTutorialStep.TAP_BACK).themeMode)
    }

    @Test
    fun `observing snapshot updates activeStep, progress, flags, and sampleState`() {
        val viewModel = SettingsTutorialViewModel(flowController)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(
                stepIndex = SettingsTutorialStep.SELECT_LIGHT.ordinal,
                currentGlobalStep = 2,
                totalSteps = 5,
                canGoBack = true,
                isFinalStep = false,
            ),
        )
        var state = viewModel.uiState.value
        assertEquals(SettingsTutorialStep.SELECT_LIGHT, state.activeStep)
        assertEquals(TutorialProgress(currentStep = 2, totalSteps = 5), state.progress)
        assertTrue(state.canGoBack)
        assertFalse(state.isFinalStep)
        assertEquals(ThemeMode.DARK, state.sampleState.themeMode)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(
                stepIndex = SettingsTutorialStep.TAP_BACK.ordinal,
                currentGlobalStep = 4,
                totalSteps = 4,
                canGoBack = true,
                isFinalStep = true,
            ),
        )
        state = viewModel.uiState.value
        assertEquals(SettingsTutorialStep.TAP_BACK, state.activeStep)
        assertEquals(TutorialProgress(currentStep = 4, totalSteps = 4), state.progress)
        assertTrue(state.isFinalStep)
        assertEquals(ThemeMode.SYSTEM, state.sampleState.themeMode)
    }

    @Test
    fun `snapshot with identical activeStep preserves off-step preview theme`() {
        flowController = FakeTutorialFlowController(
            TutorialSegmentSnapshot.Active(
                stepIndex = SettingsTutorialStep.SELECT_DARK.ordinal,
                currentGlobalStep = 1,
                totalSteps = 4,
            ),
        )
        val viewModel = SettingsTutorialViewModel(flowController)
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(
                stepIndex = SettingsTutorialStep.SELECT_DARK.ordinal,
                currentGlobalStep = 1,
                totalSteps = 5,
                canGoBack = true,
            ),
        )

        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)
        assertTrue(viewModel.uiState.value.canGoBack)
    }

    @Test
    fun `Exiting snapshot clears activeStep while preserving sampleState`() {
        flowController = FakeTutorialFlowController(
            TutorialSegmentSnapshot.Active(
                stepIndex = SettingsTutorialStep.SELECT_SYSTEM.ordinal,
                currentGlobalStep = 3,
                totalSteps = 4,
                canGoBack = true,
                isFinalStep = false,
            ),
        )
        val viewModel = SettingsTutorialViewModel(flowController)
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)

        flowController.emitSnapshot(TutorialSegmentSnapshot.Exiting)

        val state = viewModel.uiState.value
        assertNull(state.activeStep)
        assertNull(state.progress)
        assertFalse(state.canGoBack)
        assertFalse(state.isFinalStep)
        assertEquals(ThemeMode.LIGHT, state.sampleState.themeMode)
    }

    @Test
    fun `matching theme selection calls flowController next for each theme step`() {
        flowController = FakeTutorialFlowController(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.SELECT_DARK.ordinal),
        )
        val viewModel = SettingsTutorialViewModel(flowController)

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.DARK)),
        )
        assertEquals(listOf(SettingsTutorialSegment.id), flowController.nextIds)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.SELECT_LIGHT.ordinal),
        )
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )
        assertEquals(2, flowController.nextIds.size)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.SELECT_SYSTEM.ordinal),
        )
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.SYSTEM)),
        )
        assertEquals(3, flowController.nextIds.size)
    }

    @Test
    fun `non-matching theme selection previews theme without advancing`() {
        flowController = FakeTutorialFlowController(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.SELECT_DARK.ordinal),
        )
        val viewModel = SettingsTutorialViewModel(flowController)

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT)),
        )

        assertTrue(flowController.nextIds.isEmpty())
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.sampleState.themeMode)
    }

    @Test
    fun `BackClicked calls next only when activeStep is TAP_BACK`() {
        val viewModel = SettingsTutorialViewModel(flowController)
        viewModel.onIntent(SettingsTutorialIntent.BackClicked)
        assertTrue(flowController.nextIds.isEmpty())

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.SELECT_DARK.ordinal),
        )
        viewModel.onIntent(SettingsTutorialIntent.BackClicked)
        assertTrue(flowController.nextIds.isEmpty())

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.TAP_BACK.ordinal),
        )
        viewModel.onIntent(SettingsTutorialIntent.BackClicked)
        assertEquals(listOf(SettingsTutorialSegment.id), flowController.nextIds)
    }

    @Test
    fun `navigation intents forward directly to flowController`() {
        val viewModel = SettingsTutorialViewModel(flowController)

        viewModel.onIntent(SettingsTutorialIntent.NextClicked)
        viewModel.onIntent(SettingsTutorialIntent.PreviousClicked)
        viewModel.onIntent(SettingsTutorialIntent.SkipClicked)
        viewModel.onIntent(SettingsTutorialIntent.ExitAnimationFinished)

        assertEquals(listOf(SettingsTutorialSegment.id), flowController.nextIds)
        assertEquals(listOf(SettingsTutorialSegment.id), flowController.previousIds)
        assertEquals(listOf(SettingsTutorialSegment.id), flowController.skipIds)
        assertEquals(listOf(SettingsTutorialSegment.id), flowController.exitFinishedIds)
    }

    @Test
    fun `non-theme intents and theme selection when activeStep is null are ignored`() {
        val viewModel = SettingsTutorialViewModel(flowController)

        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.ThemeModeSelected(ThemeMode.DARK)),
        )
        assertTrue(flowController.nextIds.isEmpty())
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)

        flowController.emitSnapshot(
            TutorialSegmentSnapshot.Active(stepIndex = SettingsTutorialStep.SELECT_DARK.ordinal),
        )
        viewModel.onIntent(SettingsTutorialIntent.SettingsAction(SettingsIntent.ErrorMessageDismissed))
        viewModel.onIntent(
            SettingsTutorialIntent.SettingsAction(SettingsIntent.TutorialAutoLaunchConsumed),
        )
        assertTrue(flowController.nextIds.isEmpty())
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.sampleState.themeMode)
    }
}
