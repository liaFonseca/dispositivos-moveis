package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.data.repository.UserRepository
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.SortOrder
import com.grupo.trilhos.model.User
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreMode { POSTS, USERS }

data class ExploreUiState(
    val query: String = "",
    val mode: ExploreMode = ExploreMode.POSTS,
    val category: Category? = null,
    val sort: SortOrder = SortOrder.RECENT,
    val posts: List<Post> = emptyList(),
    val users: List<User> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Pesquisa de conteúdos (Pessoa B) e de utilizadores (Pessoa A).
 * Todos podem pesquisar, incluindo visitantes.
 */
class ExploreViewModel(
    private val postRepository: PostRepository,
    private val userRepository: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        search()
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        search(debounceMs = 400)   // espera o utilizador parar de escrever
    }

    fun setMode(mode: ExploreMode) {
        _uiState.update { it.copy(mode = mode) }
        search()
    }

    fun setCategory(category: Category?) {
        _uiState.update { it.copy(category = category) }
        search()
    }

    fun setSort(sort: SortOrder) {
        _uiState.update { it.copy(sort = sort) }
        search()
    }

    private fun search(debounceMs: Long = 0) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(debounceMs)
            val state = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                when (state.mode) {
                    ExploreMode.POSTS -> {
                        val posts = postRepository.search(state.query, state.category, state.sort)
                        _uiState.update { it.copy(posts = posts) }
                    }
                    ExploreMode.USERS -> {
                        val users = if (state.query.isBlank()) emptyList() else userRepository.searchUsers(state.query)
                        _uiState.update { it.copy(users = users) }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Pesquisa indisponível de momento") }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}
