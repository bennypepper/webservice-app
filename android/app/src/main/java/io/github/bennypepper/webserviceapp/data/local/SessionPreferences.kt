package io.github.bennypepper.webserviceapp.data.local

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import io.github.bennypepper.webserviceapp.BuildConfig
import io.github.bennypepper.webserviceapp.data.model.AppMode
import io.github.bennypepper.webserviceapp.data.model.ServerUrlValidator

class SessionPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var appMode: AppMode
        get() = if (prefs.getString(KEY_MODE, AppMode.DEMO.name) == AppMode.SERVER.name) {
            AppMode.SERVER
        } else {
            AppMode.DEMO
        }
        set(value) {
            prefs.edit { putString(KEY_MODE, value.name) }
        }

    var isLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_LOGGED_IN, false)
        set(value) {
            prefs.edit { putBoolean(KEY_LOGGED_IN, value) }
        }

    var authToken: String
        get() = prefs.getString(KEY_TOKEN, "").orEmpty()
        set(value) {
            prefs.edit { putString(KEY_TOKEN, value) }
        }

    var username: String
        get() = prefs.getString(KEY_USERNAME, "").orEmpty()
        set(value) {
            prefs.edit { putString(KEY_USERNAME, value) }
        }

    var serverUrl: String
        get() {
            val saved = prefs.getString(KEY_SERVER_URL, BuildConfig.DEFAULT_BASE_URL).orEmpty()
            return ServerUrlValidator.normalizeOrNull(saved) ?: BuildConfig.DEFAULT_BASE_URL
        }
        set(value) {
            val normalized = ServerUrlValidator.normalizeOrNull(value) ?: return
            prefs.edit { putString(KEY_SERVER_URL, normalized) }
        }

    var isDemoSeeded: Boolean
        get() = prefs.getBoolean(KEY_DEMO_SEEDED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_DEMO_SEEDED, value) }
        }

    var nightMode: Int
        get() = prefs.getInt(KEY_NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        set(value) {
            prefs.edit { putInt(KEY_NIGHT_MODE, value) }
        }

    fun startDemoSession() {
        prefs.edit {
            putString(KEY_MODE, AppMode.DEMO.name)
            putBoolean(KEY_LOGGED_IN, true)
            putString(KEY_USERNAME, "demo")
            remove(KEY_TOKEN)
        }
    }

    fun saveServerSession(token: String, username: String) {
        prefs.edit {
            putString(KEY_MODE, AppMode.SERVER.name)
            putBoolean(KEY_LOGGED_IN, true)
            putString(KEY_TOKEN, token)
            putString(KEY_USERNAME, username)
        }
    }

    fun clearSession() {
        prefs.edit {
            putBoolean(KEY_LOGGED_IN, false)
            remove(KEY_TOKEN)
            remove(KEY_USERNAME)
        }
    }

    companion object {
        private const val PREFS_NAME = "student_registry_prefs"
        private const val KEY_MODE = "app_mode"
        private const val KEY_LOGGED_IN = "is_logged_in"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_USERNAME = "username"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_DEMO_SEEDED = "demo_seeded"
        private const val KEY_NIGHT_MODE = "night_mode"
    }
}
