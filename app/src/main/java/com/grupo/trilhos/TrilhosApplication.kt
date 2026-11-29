package com.grupo.trilhos

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.grupo.trilhos.di.ServiceLocator
import com.grupo.trilhos.notifications.NotificationHelper
import com.grupo.trilhos.worker.NotificationWorker
import com.grupo.trilhos.worker.SyncWorker
import java.util.concurrent.TimeUnit

/** Registada no AndroidManifest (android:name=".TrilhosApplication"). Corre antes de qualquer ecrã (Lab 7). */
class TrilhosApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        NotificationHelper(this).createChannel()   // Lab 9: o canal tem de existir antes de notificar
        schedulePeriodicWork()
    }

    private fun schedulePeriodicWork() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Atualiza a cache do feed de 6 em 6 horas (Lab 7)
        val sync = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        // Procura novidades para notificar. 15 min é o mínimo que o WorkManager permite.
        val notifications = PeriodicWorkRequestBuilder<NotificationWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        val workManager = WorkManager.getInstance(this)
        workManager.enqueueUniquePeriodicWork("feed_sync", ExistingPeriodicWorkPolicy.KEEP, sync)
        workManager.enqueueUniquePeriodicWork("notifications_check", ExistingPeriodicWorkPolicy.KEEP, notifications)
    }
}
