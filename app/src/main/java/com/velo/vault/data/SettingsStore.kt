package com.velo.vault.data

import android.content.Context

class SettingsStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("velo_settings_v1", Context.MODE_PRIVATE)

    var value: VaultSettings
        get() = VaultSettings(
            onboardingDone = preferences.getBoolean("onboarding_done", false),
            lockEnabled = preferences.getBoolean("lock_enabled", true),
            biometricEnabled = preferences.getBoolean("biometric_enabled", false),
            pinHash = preferences.getString("pin_hash", null),
            remindersEnabled = preferences.getBoolean("reminders_enabled", true),
            effectsIntensity = preferences.getFloat("effects_intensity", 1f),
            hapticsEnabled = preferences.getBoolean("haptics_enabled", true),
            reducedMotion = preferences.getBoolean("reduced_motion", false),
            lastReminderPermissionRequest = preferences.getLong("reminder_permission_request", 0L)
        )
        set(value) {
            preferences.edit()
                .putBoolean("onboarding_done", value.onboardingDone)
                .putBoolean("lock_enabled", value.lockEnabled)
                .putBoolean("biometric_enabled", value.biometricEnabled)
                .putString("pin_hash", value.pinHash)
                .putBoolean("reminders_enabled", value.remindersEnabled)
                .putFloat("effects_intensity", value.effectsIntensity)
                .putBoolean("haptics_enabled", value.hapticsEnabled)
                .putBoolean("reduced_motion", value.reducedMotion)
                .putLong("reminder_permission_request", value.lastReminderPermissionRequest)
                .apply()
        }
}
