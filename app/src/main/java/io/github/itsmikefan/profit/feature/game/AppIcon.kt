package io.github.itsmikefan.profit.feature.game

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.itsmikefan.profit.HomeActivity

/** Switches the launcher icon between the two activity aliases in the manifest. */
object AppIcon {
    const val DEFAULT = "default"
    const val EMBER = "ember"

    fun set(context: Context, icon: String) {
        val pm = context.packageManager
        fun alias(name: String, on: Boolean) = pm.setComponentEnabledSetting(
            ComponentName(context, "${HomeActivity::class.java.packageName}.$name"),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        // Enable the new one first so the app always has a launcher entry.
        alias(if (icon == EMBER) "EmberLauncher" else "MainActivity", true)
        alias(if (icon == EMBER) "MainActivity" else "EmberLauncher", false)
    }
}
