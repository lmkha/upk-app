package com.example.upk.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.upk.core.ui.tutorial.tutorialTarget
import com.example.upk.home.ui.tutorial.HomeTutorialTarget

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    onNavigateToSettings: () -> Unit,
    onNavigateToTutorial: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateToTutorial by rememberUpdatedState(onNavigateToTutorial)

    LaunchedEffect(uiState.shouldAutoLaunchTutorial) {
        if (uiState.shouldAutoLaunchTutorial) {
            viewModel.onIntent(HomeIntent.TutorialAutoLaunchConsumed)
            currentOnNavigateToTutorial()
        }
    }

    HomeContent(
        onNavigateToSettings = onNavigateToSettings,
        modifier = modifier,
    )
}

@Composable
internal fun HomeContent(
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("UPK App")
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onNavigateToSettings,
            modifier = Modifier.tutorialTarget(HomeTutorialTarget.OPEN_SETTINGS_BUTTON),
        ) {
            Text("Open Settings")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeContentPreview() {
    MaterialTheme {
        Surface {
            HomeContent(onNavigateToSettings = {})
        }
    }
}
