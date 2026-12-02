package com.personalfinance.tracker.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An installation-local privacy preference, outside financial backups. */
class ScreenshotProtectionStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("screen_privacy", Context.MODE_PRIVATE)
    private val mutableEnabled = MutableStateFlow(preferences.getBoolean("protect_screenshots", true))
    val enabled = mutableEnabled.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("protect_screenshots", enabled).apply()
        mutableEnabled.value = enabled
    }
}
