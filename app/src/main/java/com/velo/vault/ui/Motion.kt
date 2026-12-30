package com.velo.vault.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import com.velo.vault.data.VaultSettings

/** One spring vocabulary shared by bars, cards, menus, unlock and result reordering. */
object MotionTokens {
    val gentle: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )
    val decisive: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
    val quick: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessVeryLow
    )
}

enum class VeloHaptic { Unlock, Save, Delete, Error }

val LocalVeloMotion = staticCompositionLocalOf<VeloMotionController?> { null }

class VeloMotionController(private val settings: VaultSettings) {
    var attachView: View? = null
    val reduced: Boolean get() = settings.reducedMotion
    val intensity: Float get() = settings.effectsIntensity.coerceIn(0f, 1f)
    val enabled: Boolean get() = !settings.reducedMotion && intensity > 0f

    fun haptic(kind: VeloHaptic) {
        if (!settings.hapticsEnabled) return
        val constant = when (kind) {
            VeloHaptic.Unlock -> HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            VeloHaptic.Save -> HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            VeloHaptic.Delete -> HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            VeloHaptic.Error -> HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
        }
        val view = attachView ?: return
        when (kind) {
            VeloHaptic.Unlock -> view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY, constant)
            VeloHaptic.Save -> view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, constant)
            VeloHaptic.Delete -> view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE, constant)
            VeloHaptic.Error -> view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, constant)
        }
    }
}

@Composable
fun rememberVeloMotion(settings: VaultSettings): VeloMotionController {
    val view = LocalView.current
    return remember(settings) {
        VeloMotionController(settings).also { it.attachView = view }
    }
}
