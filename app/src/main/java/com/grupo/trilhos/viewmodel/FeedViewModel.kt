package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUiState(
    val sort: SortOrder = SortOrder.RECENT,   // por defeito: mais recentes primeiro
    val category: Category? = null,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Feed principal. Visitantes veem por popularidade; utilizadores registados veem primeiro
 * o que é dos seus interesses / de quem seguem (quem decide é o repositório/servidor).
 * Dono: Pessoa B.
 */
class FeedViewModel(private val postRepository: PostRepository) : ViewModel() {

    /** Vem da cache local: continua visível mesmo sem rede (Lab 6). */
    val posts: StateFlow<List<Post>> = postRepository.observeFeed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun setSort(sort: SortOrder) {
        _uiState.update { it.copy(sort = sort) }
        refresh()
    }

    fun setCategory(category: Category?) {
        _uiState.update { it.copy(category = category) }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                postRepository.refreshFeed(_uiState.value.sort, _uiState.value.category)
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Sem ligação — a mostrar conteúdos guardados") }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }
}
