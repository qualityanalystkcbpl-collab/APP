package com.bengalilivenews.ticker.config

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/**
 * Versioned DataStore migration helper ensuring future app updates (1.1.0 -> 1.2.0 -> 2.0.0)
 * upgrade seamlessly without losing user settings, cached news, or seen headline history.
 */
object PreferencesMigration {
    const val CURRENT_SCHEMA_VERSION = 3

    private val KEY_SCHEMA_VERSION = intPreferencesKey("prefs_schema_version")
    private val KEY_SPEED = stringPreferencesKey("speed")
    private val KEY_TICKER_HEIGHT = stringPreferencesKey("ticker_height")
    private val KEY_AUTO_THEME_ROTATE = booleanPreferencesKey("auto_theme_rotate_2h")
    private val KEY_NEXT_THEME_CHANGE_AT = longPreferencesKey("next_theme_change_at_ms")
    private val KEY_REFRESH_INTERVAL_MINUTES = intPreferencesKey("refresh_interval_minutes")
    private val KEY_LEGACY_REFRESH_SECONDS = intPreferencesKey("refresh_interval_sec")

    fun createMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences): Boolean {
            val existingVersion = currentData[KEY_SCHEMA_VERSION] ?: 1
            return existingVersion < CURRENT_SCHEMA_VERSION
        }

        override suspend fun migrate(currentData: Preferences): Preferences {
            val mutable = currentData.toMutablePreferences()
            val existingVersion = currentData[KEY_SCHEMA_VERSION] ?: 1

            if (existingVersion < 2) {
                // Preserve existing speed if already set; otherwise leave default VERY_SLOW
                if (!mutable.contains(KEY_AUTO_THEME_ROTATE)) {
                    mutable[KEY_AUTO_THEME_ROTATE] = true
                }
                if (!mutable.contains(KEY_NEXT_THEME_CHANGE_AT)) {
                    mutable[KEY_NEXT_THEME_CHANGE_AT] =
                        System.currentTimeMillis() + TickerThemeConfig.THEME_ROTATION_INTERVAL_MS
                }
                if (!mutable.contains(KEY_REFRESH_INTERVAL_MINUTES)) {
                    mutable[KEY_REFRESH_INTERVAL_MINUTES] = RssFeedConfig.DEFAULT_REFRESH_INTERVAL_MINUTES
                }
                mutable.remove(KEY_LEGACY_REFRESH_SECONDS)
            }

            if (existingVersion < 3) {
                val prevInterval = mutable[KEY_REFRESH_INTERVAL_MINUTES]
                if (prevInterval == null || prevInterval == 120) {
                    mutable[KEY_REFRESH_INTERVAL_MINUTES] = RssFeedConfig.DEFAULT_REFRESH_INTERVAL_MINUTES
                }
                mutable[KEY_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            }

            return mutable.toPreferences()
        }

        override suspend fun cleanUp() {
            // No destructive cleanup: cached articles and user preferences are always preserved
        }
    }
}
