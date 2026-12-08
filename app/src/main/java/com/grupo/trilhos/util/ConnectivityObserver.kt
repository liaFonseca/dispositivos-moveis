package com.grupo.trilhos.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Diz se há Internet, em tempo real. Serve para os requisitos opcionais:
 * "functionalities should adapt based on connectivity" e "gracefully degrade".
 * Ex.: sem rede -> mostrar aviso "offline", desativar Publicar, mostrar o feed em cache.
 */
class ConnectivityObserver(context: Context) {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    fun isOnlineNow(): Boolean {
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** true quando a ligação é "medida" (dados móveis) -> podemos pedir fotos em qualidade mais baixa. */
    fun isMetered(): Boolean = manager.isActiveNetworkMetered

    /**
     * Versão "em tempo real" do isMetered(): muda quando a pessoa passa de Wi-Fi para dados móveis e vice-versa.
     * Usado para pedir miniaturas das fotos em vez do original.
     */
    fun observeMetered(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
            }
        }
        trySend(isMetered())
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    fun observe(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            // Perdeu-se a rede principal. Não perguntamos isOnlineNow() aqui porque o Android ainda pode
            // devolver a rede que acabou de cair; se houver outra, o onAvailable volta a mandar true.
            override fun onLost(network: Network) { trySend(false) }
        }
        trySend(isOnlineNow())
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
