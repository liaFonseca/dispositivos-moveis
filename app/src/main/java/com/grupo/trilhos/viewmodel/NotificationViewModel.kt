
package com.grupo.trilhos.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.grupo.trilhos.notifications.NotificationPoller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NotificationsViewModel(
    application: Application
) : AndroidViewModel(application) {

    /** Chamado de 15 em 15 s enquanto a app está aberta (ver TrilhosApp). */
    suspend fun pollNotifications() {
        withContext(Dispatchers.IO) {
            try {
                // A mesma lógica do NotificationWorker (app fechada): ver NotificationPoller
                NotificationPoller.poll(getApplication())
            } catch (e: Exception) {
                // Sem rede ou servidor em baixo: a data não muda e tenta-se outra vez na próxima consulta
            }
        }
    }
}
