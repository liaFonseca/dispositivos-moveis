package com.grupo.trilhos.model

data class Comment(
    val id: String,
    val postId: String,
    val authorId: String,
    val authorUsername: String,
    val text: String,
    val createdAt: Long,
)

data class FavoriteList(
    val id: String,
    val name: String,
    val postIds: List<String>,
)

data class Message(
    val id: String,
    val fromUserId: String,
    val fromUsername: String,
    val toUserId: String,
    val text: String,
    val sharedPostId: String?,   // preenchido quando é uma partilha de conteúdo
    val createdAt: Long,
)

data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val postId: String?,
    val createdAt: Long,
)
