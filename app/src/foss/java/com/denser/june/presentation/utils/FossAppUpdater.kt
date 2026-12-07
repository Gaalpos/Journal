package com.denser.june.presentation.utils

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext

/**
 * Updates the FOSS build from its GitHub release: downloads the APK and installs it through
 * a [PackageInstaller] session. Android shows its own confirmation before installing.
 */
class FossAppUpdater(private val client: OkHttpClient) : AppUpdater {

    override val canInstallInApp = true

    private fun updatesDir(context: Context) = File(context.cacheDir, "updates")

    override fun hasInstallPermission(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    override fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    override suspend fun download(context: Context, url: String, onProgress: (Float?) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = updatesDir(context).apply { deleteRecursively(); mkdirs() }
            val target = File(dir, "update.apk")
            val partial = File(dir, "update.apk.part")
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "JournalApp/${context.packageName}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty download")
                val total = body.contentLength().takeIf { it > 0 }
                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        var lastReported = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            val percent = total?.let { (copied * 100 / it).toInt() } ?: -1
                            if (percent != lastReported) {
                                lastReported = percent
                                withContext(Dispatchers.Main) {
                                    onProgress(total?.let { copied.toFloat() / it })
                                }
                            }
                        }
                    }
                }
            }
            if (!partial.renameTo(target)) throw IOException("Could not save the update")
            target
        }

    override fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Skips the prompt where Android allows it; otherwise the user confirms.
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("update.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, UpdateInstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(callback.intentSender)
        }
    }

    override fun cleanUp(context: Context) {
        updatesDir(context).deleteRecursively()
    }
}

/** Receives the install session's result and shows Android's confirmation when asked to. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
            }
            // On success Android replaces the app, which restarts on the new version.
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Toast.makeText(
                    context,
                    context.getString(com.denser.june.core.R.string.update_install_failed, message ?: "?"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
