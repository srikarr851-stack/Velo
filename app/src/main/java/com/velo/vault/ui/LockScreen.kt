package com.velo.vault.ui

import android.content.Context
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.velo.vault.AppViewModel

@Composable
fun LockScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var pin by rememberSaveable { mutableStateOf("") }
    var biometricError by remember { mutableStateOf<String?>(null) }
    val settings = LocalVeloSettings.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val prompt = remember(activity) {
        activity?.let {
            BiometricPrompt(
                it,
                ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        biometricError = null
                        viewModel.unlockWithBiometric()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        biometricError = errString.toString()
                    }

                    override fun onAuthenticationFailed() {
                        biometricError = "That biometric was not recognized. Try again or use your PIN."
                    }
                }
            )
        }
    }

    fun authenticate() {
        if (prompt == null) {
            biometricError = "Biometric unlock is unavailable on this phone."
            return
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Velo")
            .setSubtitle("Your documents remain on this phone.")
            .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(settings.biometricEnabled) {
        if (settings.biometricEnabled && viewModel.biometricAvailable()) authenticate()
    }

    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VeilLogo(sizeDp = 84)
        Text("Veil is closed", Modifier.padding(top = 24.dp), style = MaterialTheme.typography.displayMedium)
        Text(
            "Unlock to return to your documents.",
            Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = VeloMuted
        )
        if (settings.pinHash != null) {
            VeloTextField(
                pin,
                onValueChange = { pin = it.take(8) },
                label = "PIN",
                password = true,
                modifier = Modifier.padding(top = 30.dp)
            )
            VeloButton(
                "Unlock with PIN",
                onClick = { viewModel.unlockWithPin(pin) },
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                accent = true,
                haptic = VeloHaptic.Unlock
            )
        }
        if (settings.biometricEnabled) {
            VeloButton("Use fingerprint / face", onClick = ::authenticate, modifier = Modifier.padding(top = 12.dp))
        }
        biometricError?.let {
            Text(it, Modifier.padding(top = 16.dp), color = VeloRose, style = MaterialTheme.typography.bodyMedium)
        }
        if (settings.pinHash == null && !settings.biometricEnabled) {
            Text(
                "Lock setup is incomplete. Return to onboarding to choose a PIN or biometric.",
                Modifier.padding(top = 18.dp),
                color = VeloRose,
                style = MaterialTheme.typography.bodyMedium
            )
            VeloButton(
                "Finish lock setup",
                onClick = { viewModel.updateSettings { settings -> settings.copy(onboardingDone = false) } },
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        uiState.error?.let {
            Text(it, Modifier.padding(top = 16.dp), color = VeloRose)
        }
    }
}
