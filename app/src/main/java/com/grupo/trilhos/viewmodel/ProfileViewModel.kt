package com.grupo.trilhos.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.data.repository.UserRepository
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val user: User? = null,
    val posts: List<Post> = emptyList(),
    val isMe: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

/**
 * Perfil: username, descrição e publicações (requisito obrigatório). Dono: Pessoa A.
 * Rota "profile/{userId}"; userId = "me" mostra o perfil de quem tem login.
 */
class ProfileViewModel(
    savedStateHandle: SavedStateHandle,
    private val sessionManager: SessionManager,
    private val userRepository: UserRepository,
    private val postRepository: PostRepository,
) : ViewModel() {

    val requestedId: String = savedStateHandle["userId"] ?: "me"

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            val session = sessionManager.currentSession()
            val userId = if (requestedId == "me") session?.userId else requestedId
            if (userId == null) {
                _uiState.value = ProfileUiState(isLoading = false, isLoggedIn = false)   // visitante ou logout
                return@launch
            }
            try {
                val user = userRepository.getUser(userId)
                val posts = runCatching { postRepository.getUserPosts(userId) }.getOrDefault(emptyList())
                _uiState.update {
                    // errorMessage = null: apaga um erro de uma tentativa anterior (ex.: sessão antiga)
                    it.copy(user = user, posts = posts, isMe = userId == session?.userId,
                        isLoggedIn = session != null, isLoading = false, errorMessage = null)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Perfil indisponível de momento") }
            }
        }
    }

    fun toggleFollow() {
        val user = _uiState.value.user ?: return
        viewModelScope.launch {
            try {
                if (user.isFollowedByMe) userRepository.unfollow(user.id) else userRepository.follow(user.id)
                load()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Não foi possível seguir") }
            }
        }
    }
}
