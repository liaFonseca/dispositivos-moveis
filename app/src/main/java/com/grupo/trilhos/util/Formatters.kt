package com.grupo.trilhos.util

import java.util.Locale
import kotlin.math.roundToInt

/** Formatação de distância, tempo e pace das caminhadas/corridas. Kotlin puro: fácil de testar (Lab 10). */
object Formatters {

    /** Segundos por km, ex.: 10 km em 45:50 -> 275 (= 4:35 /km). null se faltar distância ou tempo. */
    fun paceSecondsPerKm(distanceMeters: Double?, durationSeconds: Int?): Int? {
        if (distanceMeters == null || durationSeconds == null || distanceMeters <= 0 || durationSeconds <= 0) return null
        return (durationSeconds / (distanceMeters / 1000.0)).roundToInt()
    }

    /** 275 -> "4:35 /km" */
    fun pace(secondsPerKm: Int): String = "%d:%02d /km".format(secondsPerKm / 60, secondsPerKm % 60)

    /** 8200.0 -> "8,2 km" (com vírgula, como em Portugal) */
    fun distance(meters: Double): String =
        String.format(Locale.forLanguageTag("pt-PT"), "%.1f km", meters / 1000.0)

    /** 2750 -> "45:50"; 9930 -> "2:45:30" */
    fun duration(totalSeconds: Int): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
