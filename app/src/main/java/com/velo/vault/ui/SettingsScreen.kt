package com.velo.vault.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.vault.AppViewModel

@Composable
fun SettingsScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val context = LocalContext.current
    var exportPassphrase by rememberSaveable { mutableStateOf("") }
    var importPassphrase by rememberSaveable { mutableStateOf("") }
    var backupError by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        viewModel.externalActivityClosed()
        if (uri == null) return@rememberLauncherForActivityResult
        val output = context.contentResolver.openOutputStream(uri)
        if (output == null) backupError = "The selected destination could not be opened."
        else viewModel.exportBackup(exportPassphrase, output)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.externalActivityClosed()
        if (uri == null) return@rememberLauncherForActivityResult
        val input = context.contentResolver.openInputStream(uri)
        if (input == null) backupError = "The selected backup could not be opened."
        else viewModel.importBackup(importPassphrase, input)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = VeloText) }
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            }
        }
        item {
            Text("PRIVACY & LOCK", color = VeloCyan, style = MaterialTheme.typography.labelLarge)
            VeloCard(Modifier.padding(top = 10.dp)) {
                SettingRow(
                    title = "Lock when backgrounded",
                    subtitle = "Biometric or PIN is required when Velo returns.",
                    checked = settings.lockEnabled,
                    onChecked = { viewModel.setLockEnabled(it) }
                )
                SettingRow(
                    title = "Biometric unlock",
                    subtitle = if (viewModel.biometricAvailable()) "Use a strong biometric enrolled on this phone." else "No strong biometric is enrolled.",
                    checked = settings.biometricEnabled,
                    enabled = viewModel.biometricAvailable(),
                    onChecked = { viewModel.setBiometricEnabled(it) }
                )
                NewPinField(viewModel)
            }
        }
        item {
            Text("REMINDERS & MOTION", color = VeloViolet, style = MaterialTheme.typography.labelLarge)
            VeloCard(Modifier.padding(top = 10.dp)) {
                SettingRow(
                    title = "Document reminders",
                    subtitle = "Notification permission is requested only at the first reminder.",
                    checked = settings.remindersEnabled,
                    onChecked = { viewModel.updateSettings { value -> value.copy(remindersEnabled = it) } }
                )
                SettingRow(
                    title = "Haptics",
                    subtitle = "Distinct unlock, save, delete and error feedback.",
                    checked = settings.hapticsEnabled,
                    onChecked = { viewModel.updateSettings { value -> value.copy(hapticsEnabled = it) } }
                )
                SettingRow(
                    title = "Reduced motion",
                    subtitle = "Replace springs and liquid loops with immediate states.",
                    checked = settings.reducedMotion,
                    onChecked = { viewModel.updateSettings { value -> value.copy(reducedMotion = it) } }
                )
                Text("Effects intensity", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = settings.effectsIntensity,
                    onValueChange = { viewModel.updateSettings { value -> value.copy(effectsIntensity = it) } },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = VeloCyan, activeTrackColor = VeloCyan, inactiveTrackColor = VeloHairline)
                )
            }
        }
        item {
            Text("ON-DEVICE ENGINES", color = VeloCyan, style = MaterialTheme.typography.labelLarge)
            VeloCard(Modifier.padding(top = 10.dp)) {
                Text("Document scanner", style = MaterialTheme.typography.titleMedium)
                Text(uiState.scanner.statusText, Modifier.padding(top = 8.dp), color = VeloMuted, style = MaterialTheme.typography.bodyMedium)
                VeloButton("Retry scanner status", onClick = viewModel::refreshScanner, modifier = Modifier.padding(top = 12.dp))
            }
            VeloCard(Modifier.padding(top = 10.dp)) {
                Text("Gemini Nano · optional", style = MaterialTheme.typography.titleMedium)
                Text(uiState.ai.status, Modifier.padding(top = 8.dp), color = if (uiState.ai.available) VeloCyan else VeloMuted, style = MaterialTheme.typography.bodyMedium)
                if (!uiState.ai.available && !uiState.ai.downloading) {
                    VeloButton("Check / download Nano", onClick = viewModel::downloadNano, modifier = Modifier.padding(top = 12.dp))
                }
                if (uiState.ai.downloading) Text("Android AICore is downloading Nano; you can keep using search.", color = VeloViolet, style = MaterialTheme.typography.bodySmall)
                uiState.ai.error?.let { Text(it, Modifier.padding(top = 8.dp), color = VeloRose, style = MaterialTheme.typography.bodySmall) }
            }
        }
        item {
            Text("ENCRYPTED BACKUP", color = VeloViolet, style = MaterialTheme.typography.labelLarge)
            VeloCard(Modifier.padding(top = 10.dp)) {
                Text(
                    "One passphrase-protected ZIP through the Storage Access Framework. The payload uses AES-GCM with a PBKDF2-derived key. Entry paths are validated and import is staged transactionally; a failed import never damages the current vault.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VeloMuted
                )
                VeloTextField(exportPassphrase, { exportPassphrase = it }, "Export passphrase · 8+ characters", password = true, modifier = Modifier.padding(top = 14.dp))
                VeloButton(
                    "Export encrypted ZIP",
                    onClick = {
                        backupError = null
                        if (exportPassphrase.length < 8) backupError = "Use at least 8 characters for the export passphrase."
                        else {
                            viewModel.externalActivityOpened()
                            exportLauncher.launch("velo-backup.zip")
                        }
                    },
                    modifier = Modifier.padding(top = 10.dp),
                    accent = true,
                    enabled = !uiState.backupBusy
                )
                VeloTextField(importPassphrase, { importPassphrase = it }, "Import passphrase · 8+ characters", password = true, modifier = Modifier.padding(top = 14.dp))
                VeloButton(
                    "Import encrypted ZIP",
                    onClick = {
                        backupError = null
                        if (importPassphrase.length < 8) backupError = "Use at least 8 characters for the import passphrase."
                        else {
                            viewModel.externalActivityOpened()
                            importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        }
                    },
                    modifier = Modifier.padding(top = 10.dp),
                    enabled = !uiState.backupBusy
                )
                if (uiState.backupBusy) Text("Working on the backup…", color = VeloCyan, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
                backupError?.let { Text(it, color = VeloRose, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp)) }
                uiState.error?.let { Text(it, color = VeloRose, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp)) }
            }
        }
        item {
            VeloCard {
                Text("Offline by construction", style = MaterialTheme.typography.titleLarge, color = VeloCyan)
                Text(
                    "Velo does not declare INTERNET, ACCESS_NETWORK_STATE, camera, or broad storage permissions. CI inspects the final APK and fails if a network permission is merged back in.",
                    Modifier.padding(top = 8.dp),
                    color = VeloMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(enabled = enabled) { onChecked(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (enabled) VeloText else VeloMuted)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VeloMuted, modifier = Modifier.padding(top = 3.dp))
        }
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}

@Composable
private fun NewPinField(viewModel: AppViewModel) {
    var pin by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(top = 12.dp)) {
        VeloTextField(pin, { pin = it.take(8) }, "Set a new 4–8 digit PIN", password = true)
        VeloButton(
            "Save PIN",
            onClick = {
                if (viewModel.setPin(pin)) pin = ""
            },
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
