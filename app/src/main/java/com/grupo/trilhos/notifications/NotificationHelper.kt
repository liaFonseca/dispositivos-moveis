package com.grupo.trilhos.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.grupo.trilhos.MainActivity
import com.grupo.trilhos.R
import com.grupo.trilhos.model.AppNotification

/** Canal + notificações locais (Lab 9). Dono: Pessoa C. */
class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "trilhos_novidades"
        const val EXTRA_POST_ID = "post_id"
        const val EXTRA_DESTINATION = "notification_destination"
    }

    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = context.getString(R.string.notification_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission") // a permissão é verificada logo abaixo
    fun show(notification: AppNotification) {
        // Android 13+: sem permissão, não notifica (e não rebenta)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        // Tocar na notificação abre a publicação: o MainActivity lê EXTRA_POST_ID (onCreate / onNewIntent).
        // SINGLE_TOP: se a app já estiver aberta, reaproveita o ecrã (onNewIntent) em vez de o recriar.
        // Para onde vai ao tocar. Decide-se pelo post_id e não pelo título exato, para não depender
        // do texto que cada serviço do backend usa ("Novo gosto", "Novo comentário", "Nova avaliação",
        // "Nova publicação", partilhas, "Publicação enviada"...): se houver publicação, abre-a.
        val destination = when {
            notification.title == "Nova mensagem" -> "messages"
            notification.postId != null -> "post"
            else -> "home"   // ex.: "Novo seguidor"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_DESTINATION, destination)
            notification.postId?.let { putExtra(EXTRA_POST_ID, it) }
        }
        val pendingIntent = PendingIntent.getActivity(
            context, notification.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val built = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(notification.title)
            .setContentText(notification.body)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notification.id.hashCode(), built)
    }
}
