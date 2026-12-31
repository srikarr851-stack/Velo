package com.velo.vault.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.vault.AppViewModel
import kotlinx.coroutines.delay

private sealed class AppRoute {
    object Home : AppRoute()
    object Search : AppRoute()
    object Settings : AppRoute()
    object Capture : AppRoute()
    data class Detail(val id: String) : AppRoute()
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VeloApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val motion = rememberVeloMotion(state.settings)
    androidx.compose.runtime.CompositionLocalProvider(LocalVeloMotion provides motion) {
        VeloCompositionLocals(state.settings) {
            if (!state.settings.onboardingDone) {
                OnboardingScreen(viewModel)
                return@VeloCompositionLocals
            }
            if (state.settings.lockEnabled && !state.unlocked) {
                LockScreen(viewModel)
                return@VeloCompositionLocals
            }
            MainRoutes(viewModel, state.unlocked)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MainRoutes(viewModel: AppViewModel, unlocked: Boolean) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var route by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    var veilVisible by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.markReminderPermissionRequested()
    }
    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            state.settings.lastReminderPermissionRequest == 0L
        ) {
            viewModel.externalActivityOpened()
            viewModel.markReminderPermissionRequested()
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.capture, state.captureLoading, state.captureError) {
        // A failed import has no draft, but its error still belongs on the capture screen.
        if (state.capture != null || state.captureLoading || state.captureError != null) {
            route = AppRoute.Capture
        } else if (route is AppRoute.Capture) {
            route = AppRoute.Home
        }
    }
    LaunchedEffect(unlocked) {
        if (!unlocked && state.capture == null) route = AppRoute.Home
        if (unlocked) {
            veilVisible = true
            delay(900)
            veilVisible = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        SharedTransitionLayout {
            val sharedScope = this
            androidx.compose.animation.AnimatedContent(
                targetState = route,
                modifier = Modifier.fillMaxSize(),
                label = "velo-route",
                transitionSpec = { fadeIn() togetherWith fadeOut() }
            ) { current ->
                val animatedScope = this
                val sharedDocumentModifier: @Composable (String) -> Modifier = { key ->
                    with(sharedScope) {
                        Modifier.sharedElement(
                            sharedContentState = rememberSharedContentState(key = key),
                            animatedVisibilityScope = animatedScope
                        )
                    }
                }
                when (current) {
                    AppRoute.Home -> HomeScreen(
                        viewModel = viewModel,
                        onOpenDocument = { route = AppRoute.Detail(it) },
                        onOpenSearch = { route = AppRoute.Search },
                        onOpenSettings = { route = AppRoute.Settings },
                        sharedDocumentModifier = sharedDocumentModifier
                    )
                    AppRoute.Search -> SearchScreen(
                        viewModel = viewModel,
                        onBack = { route = AppRoute.Home },
                        onOpenDocument = { route = AppRoute.Detail(it) }
                    )
                    AppRoute.Settings -> SettingsScreen(viewModel, onBack = { route = AppRoute.Home })
                    AppRoute.Capture -> CaptureReviewScreen(viewModel, onBack = { route = AppRoute.Home })
                    is AppRoute.Detail -> DetailScreen(
                        viewModel = viewModel,
                        documentId = current.id,
                        onBack = { route = AppRoute.Home },
                        onRequestNotifications = requestNotifications,
                        sharedDocumentModifier = sharedDocumentModifier
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = state.notice != null,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)
        ) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), color = VeloSurface, border = androidx.compose.foundation.BorderStroke(1.dp, VeloHairline)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(state.notice.orEmpty(), Modifier.weight(1f), color = VeloText, style = MaterialTheme.typography.bodySmall)
                    if (state.notice?.contains("deleted") == true) {
                        androidx.compose.material3.TextButton(onClick = viewModel::undoDelete) { Text("Undo", color = VeloCyan) }
                    } else {
                        androidx.compose.material3.TextButton(onClick = viewModel::dismissNotice) { Text("Dismiss", color = VeloCyan) }
                    }
                }
            }
        }
        LiquidVeilOverlay(
            visible = veilVisible,
            intensity = state.settings.effectsIntensity,
            reducedMotion = state.settings.reducedMotion
        )
    }
}
