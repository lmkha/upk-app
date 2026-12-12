package com.example.upk.ui.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.example.upk.ui.navigation.UpkNavHost
import com.example.upk.ui.navigation.toAnalyticsScreenName
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

@Composable
fun App(
    modifier: Modifier = Modifier,
    onIntent: (AppIntent) -> Unit,
) {
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnIntent by rememberUpdatedState(onIntent)

    LaunchedEffect(navController, lifecycleOwner) {
        navController.currentBackStackEntryFlow
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.RESUMED)
            .mapNotNull { entry -> entry.destination.toAnalyticsScreenName() }
            .distinctUntilChanged()
            .collect { screenName ->
                currentOnIntent(AppIntent.ScreenViewed(screenName))
            }
    }

    Scaffold(modifier = modifier) { innerPadding ->
        UpkNavHost(
            navController = navController,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }
}
