package com.grupo.trilhos.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DTOs do interactions-service, lists-service e social-service (Pessoa C).

@Serializable
data class CommentDto(
    val id: String,
    @SerialName("post_id") val postId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_username") val authorUsername: String = "",
    val text: String,
    @SerialName("created_at") val createdAt: Long,
)

@Serializable
data class CommentRequest(val text: String)

@Serializable
data class MyInteractionDto(
    val liked: Boolean = false,
    val stars: Int? = null,
)

@Serializable
data class RatingRequest(val stars: Int)

@Serializable
data class FavoriteListDto(
    val id: String,
    val name: String,
    @SerialName("post_ids") val postIds: List<String> = emptyList(),
)

@Serializable
data class CreateListRequest(val name: String)

@Serializable
data class AddToListRequest(@SerialName("post_id") val postId: String)

@Serializable
data class MessageDto(
    val id: String,
    @SerialName("from_user_id") val fromUserId: String,
    @SerialName("from_username") val fromUsername: String = "",
    @SerialName("to_user_id") val toUserId: String,
    val text: String,
    @SerialName("shared_post_id") val sharedPostId: String? = null,
    @SerialName("created_at") val createdAt: Long,
)

@Serializable
data class SendMessageRequest(
    @SerialName("to_user_id") val toUserId: String,
    val text: String,
    @SerialName("shared_post_id") val sharedPostId: String? = null,
)

@Serializable
data class NotificationDto(
    val id: String,
    val title: String,
    val body: String,
    @SerialName("post_id") val postId: String? = null,
    @SerialName("created_at") val createdAt: Long,
)
