package com.grupo.trilhos.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grupo.trilhos.di.ServiceLocator
import com.grupo.trilhos.model.SortOrder
import java.io.IOException

/** Atualiza a cache local do feed em background (Lab 7). Dono: Pessoa B. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        ServiceLocator.init(applicationContext)
        return try {
            ServiceLocator.postRepository.refreshFeed(SortOrder.POPULAR, category = null)
            Result.success()
        } catch (e: IOException) {
            Result.retry()   // sem rede: o WorkManager volta a tentar mais tarde
        } catch (e: Exception) {
            Result.failure()
        }
    }
}
