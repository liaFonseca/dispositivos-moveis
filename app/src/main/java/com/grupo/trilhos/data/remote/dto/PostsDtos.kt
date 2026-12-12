package com.grupo.trilhos.data.remote.dto

import com.grupo.trilhos.model.Difficulty
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DTOs do posts-service e media-service (Pessoa B).

@Serializable
data class PostDto(
    val id: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_username") val authorUsername: String = "",
    val title: String,
    val description: String = "",
    val category: String,
    val type: String,
    @SerialName("photo_url") val photoUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("location_name") val locationName: String? = null,
    @SerialName("distance_meters") val distanceMeters: Double? = null,
    @SerialName("duration_seconds") val durationSeconds: Int? = null,
    @SerialName("difficulty") val difficulty: String? = null,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("rating_avg") val ratingAvg: Double = 0.0,
    @SerialName("rating_count") val ratingCount: Int = 0,
    val views: Int = 0,
    @SerialName("comments_count") val commentsCount: Int = 0,
    val likes: Int = 0,
)

@Serializable
data class PostsByIdsRequest(
    @SerialName("post_ids")
    val postIds: List<String>
)

@Serializable
data class CreatePostRequest(
    val title: String,
    val description: String,
    val category: String,
    val type: String,
    @SerialName("photo_url") val photoUrl: String?,
    val latitude: Double?,
    val longitude: Double?,
    @SerialName("location_name") val locationName: String?,
    @SerialName("distance_meters") val distanceMeters: Double?,
    @SerialName("duration_seconds") val durationSeconds: Int?,
    @SerialName("difficulty") val difficulty: String?,
)

@Serializable
data class StatsDto(
    @SerialName("total_posts") val totalPosts: Int = 0,
    @SerialName("total_views") val totalViews: Int = 0,
    @SerialName("total_comments") val totalComments: Int = 0,
    @SerialName("total_likes") val totalLikes: Int = 0,
    @SerialName("rating_histogram") val ratingHistogram: List<Int> = List(6) { 0 },
)

@Serializable
data class MediaDto(
    val id: String,
    val url: String,
)
