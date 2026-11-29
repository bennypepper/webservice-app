package io.github.bennypepper.webserviceapp.ui.common

import android.content.res.Configuration
import android.graphics.Color
import android.widget.ImageButton
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import io.github.bennypepper.webserviceapp.R
import io.github.bennypepper.webserviceapp.data.local.SessionPreferences

object ThemeHelper {

    fun setupEdgeToEdge(activity: ComponentActivity) {
        val isDark = isNightModeActive(activity)
        val navStyle = if (isDark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        // Top header is always Forest Green, so keep status bar icons crisp light.
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = navStyle
        )
    }

    fun isNightModeActive(activity: ComponentActivity): Boolean {
        val mask = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mask == Configuration.UI_MODE_NIGHT_YES
    }

    fun bindThemeToggleButton(
        activity: ComponentActivity,
        button: ImageButton,
        prefs: SessionPreferences
    ) {
        val darkNow = isNightModeActive(activity)
        button.setImageResource(if (darkNow) R.drawable.ic_light_mode else R.drawable.ic_dark_mode)
        button.setOnClickListener {
            val nextMode = if (isNightModeActive(activity)) {
                AppCompatDelegate.MODE_NIGHT_NO
            } else {
                AppCompatDelegate.MODE_NIGHT_YES
            }
            prefs.nightMode = nextMode
            AppCompatDelegate.setDefaultNightMode(nextMode)
        }
    }
}
