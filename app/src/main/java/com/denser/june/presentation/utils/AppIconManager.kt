package com.denser.june.presentation.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.denser.june.MainActivity
import com.denser.june.core.R

/**
 * The launcher icon colours. Each one is an `<activity-alias>` in AndroidManifest.xml
 * (same [aliasName]) pointing at MainActivity; exactly one is enabled at a time.
 */
enum class AppIcon(
    val aliasName: String,
    @param:DrawableRes val background: Int,
    @param:DrawableRes val foreground: Int,
    @param:StringRes val label: Int,
) {
    Blue("IconBlue", R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground, R.string.app_icon_blue),
    Peach("IconPeach", R.drawable.ic_launcher_background_peach, R.drawable.ic_launcher_foreground_peach, R.string.app_icon_peach),
    Green("IconGreen", R.drawable.ic_launcher_background_green, R.drawable.ic_launcher_foreground_green, R.string.app_icon_green),
    Lavender("IconLavender", R.drawable.ic_launcher_background_lavender, R.drawable.ic_launcher_foreground_lavender, R.string.app_icon_lavender),
    Dark("IconDark", R.drawable.ic_launcher_background_dark, R.drawable.ic_launcher_foreground_dark, R.string.app_icon_dark);

    companion object {
        /** Enabled in the manifest, so it is the icon until the user picks another. */
        val Default = Blue
    }
}

object AppIconManager {

    private const val PREFS = "app_icon"
    private const val KEY_PENDING = "pending"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun pending(context: Context): AppIcon? =
        prefs(context).getString(KEY_PENDING, null)
            ?.let { name -> AppIcon.entries.firstOrNull { it.name == name } }

    private fun componentFor(context: Context, icon: AppIcon) = ComponentName(
        context.packageName,
        // Aliases are declared relative to the manifest namespace (MainActivity's package),
        // which differs from the application id in the play flavor.
        "${MainActivity::class.java.`package`!!.name}.${icon.aliasName}"
    )

    /** The chosen icon, including one picked in settings but not applied yet. */
    fun current(context: Context): AppIcon = pending(context) ?: applied(context)

    private fun applied(context: Context): AppIcon {
        val pm = context.packageManager
        return AppIcon.entries.firstOrNull { icon ->
            when (pm.getComponentEnabledSetting(componentFor(context, icon))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.Default
                else -> false
            }
        } ?: AppIcon.Default
    }

    /**
     * Chooses the launcher icon. Disabling the alias the app was opened through closes
     * the app, so the change is only recorded here and made by [applyPending] once the
     * app is in the background.
     */
    fun set(context: Context, icon: AppIcon) {
        prefs(context).edit().putString(KEY_PENDING, icon.name).apply()
    }

    /**
     * Applies an icon chosen with [set]. The new alias is enabled before the others are
     * disabled so the app never has zero launcher entries. Launchers can take a few
     * seconds to refresh, and some drop the old home-screen shortcut.
     */
    fun applyPending(context: Context) {
        val icon = pending(context) ?: return
        prefs(context).edit().remove(KEY_PENDING).apply()
        if (icon == applied(context)) return
        val pm = context.packageManager
        pm.setComponentEnabledSetting(
            componentFor(context, icon),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        AppIcon.entries.filter { it != icon }.forEach { other ->
            pm.setComponentEnabledSetting(
                componentFor(context, other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
