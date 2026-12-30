package com.velo.vault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.velo.vault.AppViewModel

@Composable
fun OnboardingScreen(viewModel: AppViewModel) {
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    var pin by rememberSaveable { mutableStateOf("") }
    var useBiometric by rememberSaveable { mutableStateOf(false) }
    val settings = LocalVeloSettings.current
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            VeilLogo(sizeDp = 38)
            Text("Velo", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.headlineMedium)
        }
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            userScrollEnabled = true
        ) { page ->
            Column(Modifier.fillMaxSize().padding(vertical = 28.dp), verticalArrangement = Arrangement.Center) {
                when (page) {
                    0 -> PrivacyStep()
                    1 -> LockStep(
                        pin = pin,
                        onPin = { pin = it },
                        useBiometric = useBiometric,
                        onBiometric = { useBiometric = it },
                        biometricAvailable = viewModel.biometricAvailable()
                    )
                    2 -> ScannerStep(
                        scanner = uiState.scanner,
                        onRetry = viewModel::refreshScanner,
                        onSkip = { viewModel.completeOnboarding(pin, useBiometric) }
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            VeloButton(
                "Back",
                onClick = { if (pager.currentPage > 0) scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                enabled = pager.currentPage > 0
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(3) { index ->
                    Box(
                        Modifier.padding(4.dp).clip(CircleShape)
                            .background(if (index == pager.currentPage) VeloCyan else VeloHairline)
                            .size(7.dp)
                    )
                }
                VeloButton(
                    if (pager.currentPage == 2) "Enter Velo" else "Next",
                    onClick = {
                        if (pager.currentPage < 2) {
                            scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                        } else {
                            viewModel.completeOnboarding(pin, useBiometric)
                        }
                    },
                    accent = true
                )
            }
        }
        if (settings.onboardingDone) Text("Setup already complete", color = VeloMuted)
    }
}

@Composable
private fun PrivacyStep() {
    Text("01 / PRIVATE BY DEFAULT", color = VeloCyan, style = MaterialTheme.typography.labelLarge)
    Text(
        "Your documents stay on this phone.",
        Modifier.padding(top = 18.dp),
        style = MaterialTheme.typography.displayMedium
    )
    Text(
        "Velo has no internet permission and no account, analytics, or server. You can verify that in Android's app info → permissions. Scanning and optional Gemini Nano downloads are handled by the system, only when you choose them.",
        Modifier.padding(top = 18.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = VeloMuted
    )
}

@Composable
private fun LockStep(
    pin: String,
    onPin: (String) -> Unit,
    useBiometric: Boolean,
    onBiometric: (Boolean) -> Unit,
    biometricAvailable: Boolean
) {
    Text("02 / KEEP THE VEIL CLOSED", color = VeloViolet, style = MaterialTheme.typography.labelLarge)
    Text("Turn on fingerprint / PIN.", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.headlineLarge)
    Text(
        "Velo re-locks when you leave it. Choose a 4–8 digit PIN, or use a strong biometric enrolled on this phone.",
        Modifier.padding(top = 12.dp, bottom = 22.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = VeloMuted
    )
    VeloTextField(pin, onPin, "PIN (4–8 digits)", password = true)
    Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = useBiometric, onCheckedChange = onBiometric, enabled = biometricAvailable)
        Text(
            if (biometricAvailable) "Use fingerprint / face unlock" else "No strong biometric enrolled; PIN required",
            Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = VeloMuted
        )
    }
}

@Composable
private fun ScannerStep(
    scanner: com.velo.vault.data.ScannerUiState,
    onRetry: () -> Unit,
    onSkip: () -> Unit
) {
    Text("03 / PREPARE THE SCANNER", color = VeloCyan, style = MaterialTheme.typography.labelLarge)
    Text("Scan now, or import later.", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.headlineLarge)
    VeloCard(Modifier.padding(top = 22.dp)) {
        Text(scanner.statusText, style = MaterialTheme.typography.bodyMedium, color = VeloText)
        Text(
            "Play services and 1.7 GB+ RAM are required. The first scan may download the scanner once. No camera or broad storage permission is requested by Velo.",
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = VeloMuted
        )
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VeloButton("Retry status", onClick = onRetry)
            VeloButton("Skip, I'll import", onClick = onSkip, accent = true)
        }
    }
    Text(
        "You can always choose Import or System camera from the (+) menu.",
        Modifier.padding(top = 16.dp),
        style = MaterialTheme.typography.bodySmall,
        color = VeloMuted
    )
}
