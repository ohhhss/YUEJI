package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BackupFrequency
import com.example.data.model.CoverOrientation
import com.example.data.model.ShelfLayoutMode
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yueJiDataStore: DataStore<Preferences> by preferencesDataStore(name = "yueji_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val shelfLayoutMode: ShelfLayoutMode = ShelfLayoutMode.GRID,
    val defaultCoverOrientation: CoverOrientation = CoverOrientation.VERTICAL,
    val backupFrequency: BackupFrequency = BackupFrequency.DAILY,
    val lastAutoBackupAt: Long = 0L,
    val safBackupTreeUri: String? = null,
    val safBackupFolderLabel: String? = null
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHELF_LAYOUT = stringPreferencesKey("shelf_layout")
        val DEFAULT_COVER_ORIENTATION = stringPreferencesKey("default_cover_orientation")
        val BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val SAF_TREE_URI = stringPreferencesKey("saf_backup_tree_uri")
        val SAF_FOLDER_LABEL = stringPreferencesKey("saf_backup_folder_label")
    }

    val preferencesFlow: Flow<UserPreferences> = context.yueJiDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromNameOrDefault(prefs[Keys.THEME_MODE]),
            shelfLayoutMode = ShelfLayoutMode.fromNameOrDefault(prefs[Keys.SHELF_LAYOUT]),
            defaultCoverOrientation = CoverOrientation.fromNameOrDefault(prefs[Keys.DEFAULT_COVER_ORIENTATION]),
            backupFrequency = BackupFrequency.fromNameOrDefault(prefs[Keys.BACKUP_FREQUENCY]),
            lastAutoBackupAt = prefs[Keys.LAST_AUTO_BACKUP_AT] ?: 0L,
            safBackupTreeUri = prefs[Keys.SAF_TREE_URI],
            safBackupFolderLabel = prefs[Keys.SAF_FOLDER_LABEL]
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.yueJiDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setShelfLayoutMode(mode: ShelfLayoutMode) {
        context.yueJiDataStore.edit { it[Keys.SHELF_LAYOUT] = mode.name }
    }

    suspend fun setDefaultCoverOrientation(orientation: CoverOrientation) {
        context.yueJiDataStore.edit { it[Keys.DEFAULT_COVER_ORIENTATION] = orientation.name }
    }

    suspend fun setBackupFrequency(frequency: BackupFrequency) {
        context.yueJiDataStore.edit { it[Keys.BACKUP_FREQUENCY] = frequency.name }
    }

    suspend fun setLastAutoBackupAt(timestamp: Long) {
        context.yueJiDataStore.edit { it[Keys.LAST_AUTO_BACKUP_AT] = timestamp }
    }

    suspend fun setSafBackupTree(uriString: String?, label: String?) {
        context.yueJiDataStore.edit { prefs ->
            if (uriString == null) {
                prefs.remove(Keys.SAF_TREE_URI)
                prefs.remove(Keys.SAF_FOLDER_LABEL)
            } else {
                prefs[Keys.SAF_TREE_URI] = uriString
                if (label != null) {
                    prefs[Keys.SAF_FOLDER_LABEL] = label
                }
            }
        }
    }
}
