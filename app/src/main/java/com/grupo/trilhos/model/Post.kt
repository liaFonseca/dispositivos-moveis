package com.grupo.trilhos.model

/** Modelo de domínio de uma publicação (Kotlin puro, sem imports Android — como o Task.kt do Lab 3). */
data class Post(
    val id: String,
    val authorId: String,
    val authorUsername: String,
    val title: String,
    val description: String,
    val category: Category,
    val type: ContentType,
    val photoUrl: String?,
    val latitude: Double?,
    val longitude: Double?,
    val locationName: String? = null,   // ex.: "Trofa, Portugal" (descoberto a partir do GPS ao publicar)
    val distanceMeters: Double?,   // só para caminhadas/corridas
    val durationSeconds: Int?,     // só para caminhadas/corridas (tempo total)
    val createdAt: Long,           // epoch millis
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val views: Int = 0,
    val commentsCount: Int = 0,
    val likes: Int = 0,
    val difficulty: Difficulty? = null,
) {
    val interactions: Int get() = commentsCount + likes + ratingCount

    /** Pace médio em segundos por km (ex.: 275 = 4:35 /km), calculado a partir da distância e do tempo. */
    val paceSecondsPerKm: Int? get() = com.grupo.trilhos.util.Formatters.paceSecondsPerKm(distanceMeters, durationSeconds)
}

/** Dados recolhidos no ecrã Publicar antes de enviar para o servidor. */
data class NewPost(
    val title: String,
    val description: String,
    val category: Category,
    val type: ContentType,
    val localPhotoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
    val locationName: String?,
    val distanceMeters: Double?,
    val durationSeconds: Int?,
    val difficulty: Difficulty? = null,
)

/** Estatísticas para o dashboard do utilizador (requisito: dashboard style statistics). */
/** O que o utilizador com login já fez numa publicação (para pintar o coração e as estrelas). */
data class MyInteraction(
    val liked: Boolean = false,
    val stars: Int? = null,
)

data class PostStats(
    val totalPosts: Int,
    val totalViews: Int,
    val totalComments: Int,
    val totalLikes: Int,
    /** ratingHistogram[n] = número de avaliações com n estrelas (n = 0..5). */
    val ratingHistogram: List<Int>,
)
