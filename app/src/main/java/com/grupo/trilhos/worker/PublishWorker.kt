package com.grupo.trilhos.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grupo.trilhos.data.local.toNewPost
import com.grupo.trilhos.di.ServiceLocator
import com.grupo.trilhos.model.AppNotification
import com.grupo.trilhos.model.SortOrder
import com.grupo.trilhos.notifications.NotificationHelper
import retrofit2.HttpException
import java.io.IOException

/**
 * Envia as publicações que ficaram na fila sem rede (ver PendingPostQueue).
 * Só é executado pelo WorkManager quando há Internet. Dono: Pessoa B.
 */
class PublishWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        ServiceLocator.init(applicationContext)
        val queue = ServiceLocator.pendingPostQueue
        // Sem login não dá para publicar: ficam guardadas até a pessoa voltar a entrar
        if (ServiceLocator.sessionManager.currentSession() == null) return Result.failure()

        var sent = 0
        var lastPostId: String? = null
        var failed = false
        for (pending in queue.getAll()) {
            try {
                val post = ServiceLocator.postRepository.publish(pending.toNewPost())
                // Se o servidor guardou a sua própria cópia da foto, a nossa já não é precisa
                queue.remove(pending, deletePhoto = post.photoUrl != pending.photoUri)
                sent++
                lastPostId = post.id
            } catch (e: IOException) {
                return Result.retry()   // a rede caiu a meio: as que faltam ficam para a próxima tentativa
            } catch (e: HttpException) {
                // 401: o token ainda não foi lido do DataStore (app acabada de arrancar) -> tentar de novo
                // 5xx: o servidor está com problemas -> tentar de novo
                if (e.code() == 401 || e.code() >= 500) return Result.retry()
                Log.w("PublishWorker", "Publicação ${pending.localId} recusada pelo servidor: ${e.code()}")
                failed = true
            } catch (e: Exception) {
                Log.w("PublishWorker", "Falhou a publicação ${pending.localId}", e)
                failed = true
            }
        }

        if (sent > 0) {
            // Atualiza o feed guardado para as novas publicações aparecerem logo
            runCatching { ServiceLocator.postRepository.refreshFeed(SortOrder.RECENT, category = null) }
            NotificationHelper(applicationContext).show(
                AppNotification(
                    id = "publish_${System.currentTimeMillis()}",
                    title = "Publicação enviada",
                    body = if (sent == 1) "A publicação que fizeste offline já está online."
                    else "As $sent publicações que fizeste offline já estão online.",
                    // Só uma enviada: tocar na notificação abre-a. Várias: abre só a app (feed).
                    postId = if (sent == 1) lastPostId else null,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
        return if (failed) Result.failure() else Result.success()
    }
}
