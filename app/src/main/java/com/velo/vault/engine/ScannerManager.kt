package com.velo.vault.engine

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import com.velo.vault.data.ScannerUiState

/** Device facts are checked at runtime; no scanner availability is assumed from the APK. */
class ScannerManager(context: Context) {
    private val appContext = context.applicationContext

    fun check(): ScannerUiState {
        val playServices = try {
            appContext.packageManager.getPackageInfo("com.google.android.gms", 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
        val memory = try {
            val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            info.totalMem
        } catch (_: Exception) {
            0L
        }
        val enoughMemory = memory >= MIN_SCANNER_MEMORY
        return when {
            !playServices -> ScannerUiState(
                playServicesPresent = false,
                enoughMemory = enoughMemory,
                statusText = "Google Play services is required for scanning. Import a file or use the system camera instead.",
                canRetry = true
            )
            !enoughMemory -> ScannerUiState(
                playServicesPresent = true,
                enoughMemory = false,
                statusText = "The scanner needs 1.7 GB or more RAM. This phone is below that limit; import or use the system camera.",
                canRetry = true
            )
            else -> ScannerUiState(
                playServicesPresent = true,
                enoughMemory = true,
                statusText = "Play services found. The scanner and its models download once on first use; an internet connection is needed only for that system download.",
                canRetry = true
            )
        }
    }

    fun scanning(status: ScannerUiState): ScannerUiState = status.copy(
        scanning = true,
        statusText = "Scanner open. Play services may finish its one-time download before the viewfinder appears."
    )

    fun failed(message: String, previous: ScannerUiState): ScannerUiState = previous.copy(
        scanning = false,
        statusText = "Scanner unavailable: $message Import or use the system camera instead.",
        canRetry = true
    )

    companion object {
        const val MIN_SCANNER_MEMORY = 1_700_000_000L
    }
}
