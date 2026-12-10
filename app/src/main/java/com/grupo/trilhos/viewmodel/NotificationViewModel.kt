
package com.grupo.trilhos.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.grupo.trilhos.di.ServiceLocator
import com.grupo.trilhos.notifications.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NotificationsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val sessionManager = ServiceLocator.sessionManager
    private val socialRepository = ServiceLocator.socialRepository
    private val notificationHelper = NotificationHelper(application)

    suspend fun pollNotifications() {
        withContext(Dispatchers.IO) {
            try {
                // Só consulta notificações se houver sessão iniciada.
                if (sessionManager.currentSession() == null) return@withContext

                // Obtém a data da última consulta.
                val since = sessionManager.lastNotificationCheck()

                // Procura notificações novas no servidor.
                val notifications =
                    socialRepository.getNotificationsSince(since)

                // Apresenta as notificações recebidas.
                notifications.forEach { notification ->
                    notificationHelper.show(notification)
                }

                // Atualiza a data da última consulta após sucesso.
                sessionManager.setLastNotificationCheck(
                    System.currentTimeMillis()
                )
            } catch (e: Exception) {
                // Se ocorrer um erro, mantém a data anterior
                // para tentar novamente na próxima consulta.
            }
        }
    }
}
