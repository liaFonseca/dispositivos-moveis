package com.grupo.trilhos.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Transforma coordenadas GPS num nome legível, ex.: (41.33, -8.56) -> "Trofa, Portugal".
 * Usa o Geocoder do Android ("reverse geocoding"). Dono: Pessoa B.
 *
 * Precisa de Internet no telemóvel. Se falhar ou não houver Geocoder, devolve null
 * e a app mostra as coordenadas (degradação graciosa).
 */
class PlaceNameResolver(context: Context) {

    private val geocoder = Geocoder(context, Locale.forLanguageTag("pt-PT"))

    suspend fun nameFor(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+: versão assíncrona (não bloqueia)
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.firstOrNull()?.let(::format))
                    }

                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                })
            }
        } else {
            // Android 12 ou inferior: versão antiga, corre numa thread de I/O
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()?.let(::format)
                }.getOrNull()
            }
        }
    }

    /** "Localidade, País" — ex.: "Trofa, Portugal". Se não houver localidade, usa o concelho/distrito. */
    private fun format(address: Address): String? {
        val place = address.locality ?: address.subAdminArea ?: address.adminArea
        return listOfNotNull(place, address.countryName).distinct().joinToString(", ").ifBlank { null }
    }
}
