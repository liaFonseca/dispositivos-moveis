package com.grupo.trilhos.notifications

import android.content.Context
import com.grupo.trilhos.di.ServiceLocator
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Vai buscar as notificações novas ao social-service e mostra-as.
 * Usado pelo NotificationWorker (app fechada, de 15 em 15 min) e pelo NotificationsViewModel
 * (app aberta, de 15 em 15 s), para os dois fazerem exatamente o mesmo. Dono: Pessoa C.
 */
object NotificationPoller {

    // O Worker e o ViewModel podem correr ao mesmo tempo: assim não mostram a mesma notificação duas vezes
    private val mutex = Mutex()

    suspend fun poll(context: Context) = mutex.withLock {
        val sessionManager = ServiceLocator.sessionManager
        if (sessionManager.currentSession() == null) return@withLock   // visitantes não recebem

        // null = primeira verificação depois do login
        val since = sessionManager.lastNotificationCheck()
        val news = ServiceLocator.socialRepository.getNotificationsSince(since ?: 0L)

        // Na primeira verificação as notificações antigas só ficam marcadas como vistas:
        // senão, ao entrar, aparecia de uma vez tudo o que a conta alguma vez recebeu.
        if (since != null) {
            val helper = NotificationHelper(context)
            news.sortedBy { it.createdAt }.forEach { helper.show(it) }
        }

        // Guardamos a hora da notificação mais recente (relógio do servidor), e não a do telemóvel:
        // se o relógio do telemóvel estiver adiantado ou atrasado, não se perdem nem repetem notificações.
        val newest = news.maxOfOrNull { it.createdAt }
        sessionManager.setLastNotificationCheck(newest ?: since ?: 0L)
    }
}
