package com.grupo.trilhos

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.grupo.trilhos.notifications.NotificationHelper
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grupo.trilhos.di.ServiceLocator
import com.grupo.trilhos.navigation.TrilhosApp
import com.grupo.trilhos.ui.components.LocalUseThumbnails
import com.grupo.trilhos.ui.theme.TrilhosTheme

class MainActivity : ComponentActivity() {

    // Lab 9: no Android 13+ é preciso pedir autorização para mostrar notificações
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.d("Trilhos", "Permissão de notificações: $granted")
        }

    /**
     * Id da publicação a abrir porque a pessoa tocou numa notificação. É estado Compose:
     * quando muda, o TrilhosApp navega para o detalhe e depois volta a pô-lo a null.
     */
    private var postIdFromNotification by mutableStateOf<String?>(null)
    private var notificationDestination by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // App fechada: a notificação cria esta Activity e o id vem no Intent de arranque.
        // savedInstanceState == null evita reabrir a publicação ao rodar o ecrã (o Intent mantém-se).
        if (savedInstanceState == null) {
            postIdFromNotification = intent.getStringExtra(NotificationHelper.EXTRA_POST_ID)
            notificationDestination = intent.getStringExtra(NotificationHelper.EXTRA_DESTINATION)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val connectivity = ServiceLocator.connectivityObserver
        setContent {
            // Rede medida (dados móveis) -> todas as listas passam a pedir miniaturas (ver PostCard)
            val metered by connectivity.observeMetered().collectAsStateWithLifecycle(initialValue = connectivity.isMetered())
            TrilhosTheme {
                CompositionLocalProvider(LocalUseThumbnails provides metered) {
                    TrilhosApp(
                        openPostId = postIdFromNotification,
                        onPostOpened = { postIdFromNotification = null },
                        notificationDestination = notificationDestination,
                        onNotificationDestinationHandled = {notificationDestination = null}
                    )
                }
            }
        }
    }

    /** App já aberta: o Android não cria outra Activity, entrega aqui o Intent da notificação. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(NotificationHelper.EXTRA_POST_ID)?.let { postIdFromNotification = it }
        intent.getStringExtra(NotificationHelper.EXTRA_DESTINATION)?.let { notificationDestination = it }
    }
}
