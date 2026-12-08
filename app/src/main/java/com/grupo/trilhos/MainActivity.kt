package com.grupo.trilhos

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
                    TrilhosApp()
                }
            }
        }
    }
}
