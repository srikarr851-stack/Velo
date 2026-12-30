package com.velo.vault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import com.velo.vault.ui.VeloApp
import com.velo.vault.ui.VeloBackground
import com.velo.vault.ui.VeloTheme

class MainActivity : FragmentActivity() {
    private val vaultViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            VeloTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = VeloBackground) {
                    VeloApp(vaultViewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vaultViewModel.externalActivityClosed()
    }

    override fun onStop() {
        if (!isChangingConfigurations && vaultViewModel.shouldRelockOnStop()) {
            vaultViewModel.relock()
        }
        super.onStop()
    }
}

class VeloApplication : android.app.Application()
