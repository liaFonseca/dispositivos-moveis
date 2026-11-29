package com.grupo.trilhos.location

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await

data class SimpleLocation(val latitude: Double, val longitude: Double)

/**
 * Localização atual com o Fused Location Provider (Lab 8). Dono: Pessoa B.
 * Só chamar DEPOIS de a permissão ACCESS_FINE_LOCATION estar concedida.
 */
class LocationHelper(context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): SimpleLocation? {
        val location = client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
        return location?.let { SimpleLocation(it.latitude, it.longitude) }
    }

    // TODO (Pessoa B): para gravar a rota de uma caminhada, usar client.requestLocationUpdates(...)
    //  com um callbackFlow, guardar a lista de pontos e somar a distância (Location.distanceBetween).
}
