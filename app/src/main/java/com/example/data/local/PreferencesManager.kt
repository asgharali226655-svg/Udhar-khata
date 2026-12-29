package com.example.data.local

import android.content.Context
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.EN.code))
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _shopName = MutableStateFlow(
        prefs.getString(KEY_SHOP_NAME, "") ?: ""
    )
    val shopName: StateFlow<String> = _shopName.asStateFlow()

    private val _lastBackupTimestamp = MutableStateFlow(
        prefs.getLong(KEY_LAST_BACKUP, 0L).takeIf { it > 0L }
    )
    val lastBackupTimestamp: StateFlow<Long?> = _lastBackupTimestamp.asStateFlow()

    fun setLanguage(lang: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, lang.code).apply()
        _language.value = lang
    }

    fun setShopName(name: String) {
        val trimmed = name.trim()
        prefs.edit().putString(KEY_SHOP_NAME, trimmed).apply()
        _shopName.value = trimmed
    }

    fun setLastBackupTimestamp(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_BACKUP, timestamp).apply()
        _lastBackupTimestamp.value = timestamp
    }

    companion object {
        private const val PREFS_NAME = "smart_khata_prefs"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_SHOP_NAME = "shop_name"
        private const val KEY_LAST_BACKUP = "last_backup_ts"
    }
}
