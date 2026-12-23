package com.humboshot.koillection.offline

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.humboshot.koillection.MainApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SyncMode {
    /** Collections, items with all their data and tags, and larger images. */
    FULL,

    /** Collections and item names with small images only. */
    LIGHT;

    companion object {
        fun of(value: String?): SyncMode = entries.firstOrNull { it.name == value } ?: FULL
    }
}

/** The choices of the user for the offline copy. */
object OfflineSettings {
    private const val PREFS_NAME = "koillection_offline"
    private const val KEY_MODE = "mode"
    private const val KEY_AUTO_SYNC = "auto_sync"

    private val prefs: SharedPreferences by lazy {
        MainApplication.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _mode = MutableStateFlow(SyncMode.FULL)
    val mode: StateFlow<SyncMode> = _mode.asStateFlow()

    private val _autoSync = MutableStateFlow(false)
    val autoSync: StateFlow<Boolean> = _autoSync.asStateFlow()

    fun load() {
        _mode.value = SyncMode.of(prefs.getString(KEY_MODE, null))
        _autoSync.value = prefs.getBoolean(KEY_AUTO_SYNC, false)
    }

    fun setMode(mode: SyncMode) {
        prefs.edit { putString(KEY_MODE, mode.name) }
        _mode.value = mode
    }

    fun setAutoSync(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_AUTO_SYNC, enabled) }
        _autoSync.value = enabled
    }
}
