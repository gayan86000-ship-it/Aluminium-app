package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.documents.DocumentDesign
import com.example.documents.DocumentDesignType
import com.example.ui.theme.ThemeMode
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "alawala_settings")

data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val backendBaseUrl: String = BuildConfig.DEFAULT_BACKEND_URL,
    val cloudUsername: String = "",
    val lastSyncCheckMillis: Long = 0L,
    val lastBackupMillis: Long = 0L,
    val activeBusinessId: Int = 1,
    val appLanguage: String = "en",
    val invoiceDesign: DocumentDesign = DocumentDesign.Default,
    val quotationDesign: DocumentDesign = DocumentDesign.Default,
    val reportDesign: DocumentDesign = DocumentDesign.Default
)

val SUPPORTED_APP_LANGUAGES = setOf("en", "si", "ta")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BACKEND_URL = stringPreferencesKey("backend_base_url")
        val CLOUD_USERNAME = stringPreferencesKey("cloud_username")
        val LAST_SYNC_CHECK = longPreferencesKey("last_sync_check")
        val LAST_BACKUP = longPreferencesKey("last_backup")
        val ACTIVE_BUSINESS_ID = intPreferencesKey("active_business_id")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        fun documentDesign(businessId: Int, type: DocumentDesignType) =
            stringPreferencesKey("document_design_${businessId}_${type.name.lowercase()}")
    }

    val preferencesFlow: Flow<AppPreferencesState> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
        val businessId = prefs[Keys.ACTIVE_BUSINESS_ID] ?: 1
        AppPreferencesState(
            themeMode = theme,
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            backendBaseUrl = if (BuildConfig.BIZFLOW_EDITION) {
                BuildConfig.DEFAULT_BACKEND_URL
            } else {
                prefs[Keys.BACKEND_URL]?.let { saved ->
                    if (saved.contains("alawala-aluminium.gayan86000.workers.dev")) "https://alawala-aluminium-api.gayan86000.workers.dev" else saved
                } ?: BuildConfig.DEFAULT_BACKEND_URL
            },
            cloudUsername = prefs[Keys.CLOUD_USERNAME] ?: "",
            lastSyncCheckMillis = prefs[Keys.LAST_SYNC_CHECK] ?: 0L,
            lastBackupMillis = prefs[Keys.LAST_BACKUP] ?: 0L,
            activeBusinessId = businessId,
            appLanguage = (prefs[Keys.APP_LANGUAGE] ?: "en").takeIf { it in SUPPORTED_APP_LANGUAGES } ?: "en",
            invoiceDesign = DocumentDesign.decode(prefs[Keys.documentDesign(businessId, DocumentDesignType.INVOICE)]),
            quotationDesign = DocumentDesign.decode(prefs[Keys.documentDesign(businessId, DocumentDesignType.QUOTATION)]),
            reportDesign = DocumentDesign.decode(prefs[Keys.documentDesign(businessId, DocumentDesignType.REPORT)])
        )
    }

    suspend fun setAppLanguage(language: String) {
        require(language in SUPPORTED_APP_LANGUAGES) { "Unsupported app language" }
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun enablePin(pin: String) {
        val hash = SecurityUtils.hashPin(pin)
        context.dataStore.edit {
            it[Keys.PIN_ENABLED] = true
            it[Keys.PIN_HASH] = hash
        }
    }

    suspend fun disablePin() {
        context.dataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it[Keys.PIN_HASH] = ""
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val current = preferencesFlow.first()
        if (!current.pinEnabled || current.pinHash.isBlank()) return true
        return SecurityUtils.hashPin(pin) == current.pinHash
    }

    suspend fun setBackendUrl(url: String) {
        context.dataStore.edit { it[Keys.BACKEND_URL] = url.trim() }
    }

    suspend fun setCloudUsername(username: String) {
        context.dataStore.edit { it[Keys.CLOUD_USERNAME] = username.trim() }
    }

    suspend fun updateLastSyncCheck(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_CHECK] = millis }
    }

    suspend fun setActiveBusinessId(businessId: Int) {
        require(businessId > 0) { "Business ID must be positive" }
        context.dataStore.edit { it[Keys.ACTIVE_BUSINESS_ID] = businessId }
    }

    suspend fun updateLastBackup(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP] = millis }
    }

    suspend fun saveDocumentDesign(businessId: Int, type: DocumentDesignType, design: DocumentDesign) {
        require(businessId > 0) { "Business ID must be positive" }
        require(design.template in setOf("classic", "modern", "minimal"))
        require(design.fontScale in 0.85f..1.2f)
        require(design.hasReadableContrast()) { "Choose darker colors so white document text stays readable." }
        context.dataStore.edit { it[Keys.documentDesign(businessId, type)] = design.encode() }
    }

    suspend fun resetDocumentDesign(businessId: Int, type: DocumentDesignType) {
        require(businessId > 0) { "Business ID must be positive" }
        context.dataStore.edit { it.remove(Keys.documentDesign(businessId, type)) }
    }
}
