package com.grupo.trilhos.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DTOs = forma do JSON do users-service (Pessoa A). Mantêm-se separados do modelo de domínio (Lab 6).

@Serializable
data class RegisterRequest(
    val username: String,
    val password: String,
    val description: String,
    val interests: List<String>,
)

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: UserDto,
)

@Serializable
data class UserDto(
    val id: String,
    val username: String,
    val description: String = "",
    val interests: List<String> = emptyList(),
    val followers: Int = 0,
    val following: Int = 0,
    @SerialName("is_followed_by_me") val isFollowedByMe: Boolean = false,
)

@Serializable
data class UpdateProfileRequest(
    val description: String,
    val interests: List<String>,
)
