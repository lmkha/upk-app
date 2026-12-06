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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.upk.core.ui.tutorial.tutorialTarget
import com.example.upk.home.ui.tutorial.HomeTutorialTarget

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit,
) {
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
