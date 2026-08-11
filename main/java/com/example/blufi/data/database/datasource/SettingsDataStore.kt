package com.example.blufi.data.datasource

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "blufi_settings")

data class LocalAppSettings(
    val darkMode: Boolean = true,
    val saveToGallery: Boolean = false,
    val showTransportInSearch: Boolean = true,
    val autoScanNearby: Boolean = true,
    val shareProfilePhoto: Boolean = true,
    val smoothMotion: Boolean = true,
    val keepScreenOnInCall: Boolean = true
)

class SettingsDataStore(private val context: Context) {
    companion object {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val SAVE_TO_GALLERY = booleanPreferencesKey("save_to_gallery")
        val SHOW_TRANSPORT_IN_SEARCH = booleanPreferencesKey("show_transport_in_search")
        val AUTO_SCAN_NEARBY = booleanPreferencesKey("auto_scan_nearby")
        val SHARE_PROFILE_PHOTO = booleanPreferencesKey("share_profile_photo")
        val SMOOTH_MOTION = booleanPreferencesKey("smooth_motion")
        val KEEP_SCREEN_ON_IN_CALL = booleanPreferencesKey("keep_screen_on_in_call")
    }

    val settingsFlow: Flow<LocalAppSettings> = context.dataStore.data.map {
        LocalAppSettings(
            darkMode = it[DARK_MODE] ?: true,
            saveToGallery = it[SAVE_TO_GALLERY] ?: false,
            showTransportInSearch = it[SHOW_TRANSPORT_IN_SEARCH] ?: true,
            autoScanNearby = it[AUTO_SCAN_NEARBY] ?: true,
            shareProfilePhoto = it[SHARE_PROFILE_PHOTO] ?: true,
            smoothMotion = it[SMOOTH_MOTION] ?: true,
            keepScreenOnInCall = it[KEEP_SCREEN_ON_IN_CALL] ?: true
        )
    }

    suspend fun setDarkMode(enabled: Boolean) = context.dataStore.edit { it[DARK_MODE] = enabled }
    suspend fun setSaveToGallery(enabled: Boolean) = context.dataStore.edit { it[SAVE_TO_GALLERY] = enabled }
    suspend fun setShowTransportInSearch(enabled: Boolean) = context.dataStore.edit { it[SHOW_TRANSPORT_IN_SEARCH] = enabled }
    suspend fun setAutoScanNearby(enabled: Boolean) = context.dataStore.edit { it[AUTO_SCAN_NEARBY] = enabled }
    suspend fun setShareProfilePhoto(enabled: Boolean) = context.dataStore.edit { it[SHARE_PROFILE_PHOTO] = enabled }
    suspend fun setSmoothMotion(enabled: Boolean) = context.dataStore.edit { it[SMOOTH_MOTION] = enabled }
    suspend fun setKeepScreenOnInCall(enabled: Boolean) = context.dataStore.edit { it[KEEP_SCREEN_ON_IN_CALL] = enabled }
}
