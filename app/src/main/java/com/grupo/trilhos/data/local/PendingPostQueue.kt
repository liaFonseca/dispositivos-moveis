package com.grupo.trilhos.data.local

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.grupo.trilhos.model.NewPost
import com.grupo.trilhos.worker.PublishWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Fila de publicações feitas sem rede (Lab 7: OneTimeWorkRequest com restrição de rede).
 * 1) guarda a publicação no Room e uma cópia da foto na pasta da app;
 * 2) agenda o PublishWorker, que o WorkManager só corre quando houver Internet
 *    (mesmo que a app já esteja fechada ou o telemóvel tenha sido reiniciado).
 * Funciona com dados falsos e com o backend, porque o Worker usa o PostRepository normal.
 * Dono: Pessoa B.
 */
class PendingPostQueue(private val context: Context, private val dao: PendingPostDao) {

    val pendingCount: Flow<Int> = dao.observeCount()

    suspend fun add(newPost: NewPost) {
        val photo = newPost.localPhotoUri?.let { copyPhoto(it) }
        dao.insert(newPost.toPendingEntity(photo))
        schedule()
    }

    suspend fun getAll(): List<PendingPostEntity> = dao.getAll()

    /** Depois de enviada: sai da fila e, se o servidor já tem a foto, apaga a nossa cópia. */
    suspend fun remove(pending: PendingPostEntity, deletePhoto: Boolean) {
        dao.delete(pending.localId)
        if (deletePhoto) pending.photoUri?.let { Uri.parse(it).path?.let { path -> File(path).delete() } }
    }

    fun schedule() {
        val request = OneTimeWorkRequestBuilder<PublishWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            // Se o servidor falhar, tenta outra vez daqui a 30 s, 1 min, 2 min…
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // Nome único: várias publicações offline não criam vários Workers em paralelo.
        // APPEND_OR_REPLACE põe este pedido depois do que já existir (não se perde nenhuma publicação).
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /**
     * A foto da galeria é um content:// com autorização temporária e a da câmara está na cache,
     * que o Android pode limpar. Copiamos para filesDir para ainda existir quando a rede voltar.
     */
    private suspend fun copyPhoto(uri: String): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "pending_photos").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Não foi possível ler a foto")
        Uri.fromFile(file).toString()
    }

    companion object {
        const val WORK_NAME = "publish_pending"
    }
}
