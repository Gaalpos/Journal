package com.denser.june

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.denser.june.billing.initializePurchases
import com.denser.june.core.data.trash.BinCleanupWorker
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.core.domain.trash.BinPurgeManager
import com.denser.june.di.flavorModule
import com.denser.june.di.juneModules
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.notification.NotificationsHelper
import com.denser.june.notification.zen.ZenScheduler
import com.denser.june.widget.PhraseWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import kotlin.time.Duration.Companion.milliseconds

class JuneApplication : Application(), ImageLoaderFactory {
    private val binPurgeManager: BinPurgeManager by inject()
    private val journalPrefs: JournalPreferences by inject()
    private val imageLoader: ImageLoader by inject()
    private val folderMirror: com.denser.june.core.data.mirror.FolderMirrorManager by inject()
    private val reflectRepository: ReflectRepository by inject()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun newImageLoader(): ImageLoader = imageLoader

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@JuneApplication)
            modules(juneModules, flavorModule)
        }

        initializePurchases(this)

        NotificationsHelper(this).createNotificationChannel()
        cleanupStorage()
        folderMirror.start()
        followReflectData()
    }

    /** Keeps the next Zen moment and compass reminder scheduled and the phrases widget current, whatever changed them. */
    private fun followReflectData() {
        appScope.launch {
            reflectRepository.data.map { it.zenMoments }.distinctUntilChanged().collect {
                ZenScheduler.schedule(this@JuneApplication, it)
            }
        }
        appScope.launch {
            reflectRepository.data.distinctUntilChangedBy { it.compassReminder to it.nextCompassDate }.collect {
                ZenScheduler.scheduleCompass(this@JuneApplication, it)
            }
        }
        appScope.launch {
            reflectRepository.data.map { it.phrases }.distinctUntilChanged().collect {
                PhraseWidgetProvider.updateAll(this@JuneApplication)
            }
        }
    }

    private fun cleanupStorage() {
        appScope.launch {
            try {
                delay(3000L.milliseconds)
                binPurgeManager.purgeExpiredEntries()
                binPurgeManager.cleanupOrphanedLocalStorage(migrateLegacy = true)
                BinCleanupWorker.syncSchedule(applicationContext, journalPrefs.binRetention().first())
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
