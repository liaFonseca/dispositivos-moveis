package com.grupo.trilhos.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grupo.trilhos.di.ServiceLocator
import com.grupo.trilhos.notifications.NotificationHelper
import java.io.IOException

/**
 * Pergunta ao social-service se há novidades desde a última vez e mostra uma notificação local
 * (ex.: "A marta publicou um novo trilho"). Dono: Pessoa C. Baseado nos Labs 7 e 9.
 */
class NotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        ServiceLocator.init(applicationContext)
        ServiceLocator.sessionManager.currentSession() ?: return Result.success() // visitantes não recebem
        return try {
            val since = ServiceLocator.sessionManager.lastNotificationCheck()
            val news = ServiceLocator.socialRepository.getNotificationsSince(since)
            val helper = NotificationHelper(applicationContext)
            news.forEach { helper.show(it) }
            ServiceLocator.sessionManager.setLastNotificationCheck(System.currentTimeMillis())
            Result.success()
        } catch (e: IOException) {
            Result.retry()
        } catch (e: Exception) {
            Result.failure()
        }
    }
}

