package com.grupo.trilhos.data.remote

import com.grupo.trilhos.BuildConfig
import com.grupo.trilhos.data.remote.dto.CommentDto
import com.grupo.trilhos.data.remote.dto.FavoriteListDto
import com.grupo.trilhos.data.remote.dto.MessageDto
import com.grupo.trilhos.data.remote.dto.NotificationDto
import com.grupo.trilhos.data.remote.dto.PostDto
import com.grupo.trilhos.data.remote.dto.StatsDto
import com.grupo.trilhos.data.remote.dto.UserDto
import com.grupo.trilhos.model.AppNotification
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Comment
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.Message
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.PostStats
import com.grupo.trilhos.model.User
import kotlin.String

// Conversões DTO (rede) -> modelo de domínio (Lab 6, Part 5).

/**
 * URL da miniatura (400px) de uma foto do media-service: o mesmo caminho com "?size=thumb".
 * Fotos de fora (picsum) ou ainda locais (content://) não têm miniatura e ficam iguais.
 */
fun thumbnailUrl(url: String?): String? {
    if (url == null || !url.contains("/media/files/")) return url
    return url + (if ('?' in url) "&" else "?") + "size=thumb"
}

/**
 * As fotos do media-service vêm como caminho relativo ("/media/files/x.jpg").
 * Juntamos o BASE_URL desta app, por isso a mesma foto funciona no emulador (10.0.2.2),
 * com cabo (localhost) ou por Wi-Fi (IP do PC). Também corrige fotos antigas gravadas com outro endereço.
 * Links externos (ex.: picsum.photos) ficam iguais.
 */
fun resolveMediaUrl(url: String?): String? {
    if (url.isNullOrBlank()) return url
    val index = url.indexOf("/media/files/")
    if (index < 0) return url
    return BuildConfig.BASE_URL.trimEnd('/') + url.substring(index)
}

fun UserDto.toDomain() = User(
    id = id,
    username = username,
    description = description,
    interests = interests.map { Category.fromApi(it) },
    followers = followers,
    following = following,
    isFollowedByMe = isFollowedByMe,
)

fun PostDto.toDomain(): Post {
    return Post(
        id = id,
        authorId = authorId,
        authorUsername = authorUsername,
        title = title,
        description = description,
        category = Category.fromApi(category),
        type = ContentType.fromApi(type),
        photoUrl = resolveMediaUrl(photoUrl),
        latitude = latitude,
        longitude = longitude,
        locationName = locationName,
        distanceMeters = distanceMeters,
        durationSeconds = durationSeconds,
        createdAt = createdAt,
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
        views = views,
        commentsCount = commentsCount,
        likes = likes,
        difficulty = difficulty?.let { Difficulty.fromApi(it) },
    )
}

fun StatsDto.toDomain() = PostStats(
    totalPosts = totalPosts,
    totalViews = totalViews,
    totalComments = totalComments,
    totalLikes = totalLikes,
    ratingHistogram = ratingHistogram,
)

fun CommentDto.toDomain() = Comment(id, postId, authorId, authorUsername, text, createdAt)

fun FavoriteListDto.toDomain() = FavoriteList(id, name, postIds)

fun MessageDto.toDomain() = Message(id, fromUserId, fromUsername, toUserId, text, sharedPostId, createdAt)

fun NotificationDto.toDomain() = AppNotification(id, title, body, postId, createdAt)
