package com.grupo.trilhos.model

data class User(
    val id: String,
    val username: String,
    val description: String,
    val interests: List<Category> = emptyList(),
    val followers: Int = 0,
    val following: Int = 0,
    val isFollowedByMe: Boolean = false,
)

/** Sessão do utilizador com login feito. null = visitante. */
data class Session(
    val userId: String,
    val username: String,
    val token: String,
)
