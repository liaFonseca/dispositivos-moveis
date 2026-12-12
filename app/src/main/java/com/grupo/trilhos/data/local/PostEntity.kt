package com.grupo.trilhos.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.model.Post
import kotlin.String

/**
 * Cópia local (cache) das publicações do feed, para a app funcionar offline (Lab 5 + Lab 6).
 * [feedPosition] guarda a ordem que o servidor devolveu.
 */
@Entity(tableName = "posts")
data class PostEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val authorUsername: String,
    val title: String,
    val description: String,
    val category: String,
    val type: String,
    val photoUrl: String?,
    val latitude: Double?,
    val longitude: Double?,
    val locationName: String?,
    val distanceMeters: Double?,
    val durationSeconds: Int?,
    val createdAt: Long,
    val ratingAvg: Double,
    val ratingCount: Int,
    val views: Int,
    val commentsCount: Int,
    val likes: Int,
    val difficulty: String?,
    val feedPosition: Int,
)

fun PostEntity.toDomain() = Post(
    id = id,
    authorId = authorId,
    authorUsername = authorUsername,
    title = title,
    description = description,
    category = Category.fromApi(category),
    type = ContentType.fromApi(type),
    photoUrl = photoUrl,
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

fun Post.toEntity(position: Int) = PostEntity(
    id = id,
    authorId = authorId,
    authorUsername = authorUsername,
    title = title,
    description = description,
    category = category.name,
    type = type.name,
    photoUrl = photoUrl,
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
    difficulty = difficulty?.name,
    feedPosition = position,
)
