package com.denser.june.presentation.utils

import android.content.Context
import java.io.File

/**
 * Downloads and installs app updates from inside the app. Only the FOSS build can do this;
 * the Play build is updated by the store ([canInstallInApp] is false there).
 */
interface AppUpdater {
    val canInstallInApp: Boolean

    /** Whether Android lets this app install packages ("Install unknown apps"). */
    fun hasInstallPermission(context: Context): Boolean

    /** Opens the system screen where the user allows this app to install updates. */
    fun openInstallPermissionSettings(context: Context)

    /** Downloads the APK at [url]; [onProgress] gets 0..1, or null when the size is unknown. */
    suspend fun download(context: Context, url: String, onProgress: (Float?) -> Unit): File

    /** Hands [apk] to the system package installer, which asks the user to confirm. */
    fun install(context: Context, apk: File)

    /** Deletes downloaded update files left from earlier updates. */
    fun cleanUp(context: Context)
}

object NoInAppUpdates : AppUpdater {
    override val canInstallInApp = false
    override fun hasInstallPermission(context: Context) = false
    override fun openInstallPermissionSettings(context: Context) = Unit
    override suspend fun download(context: Context, url: String, onProgress: (Float?) -> Unit): File =
        throw UnsupportedOperationException("In-app updates are not available in this build.")
    override fun install(context: Context, apk: File) = Unit
    override fun cleanUp(context: Context) = Unit
}
