package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.repository.ListRepository
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.data.repository.SocialRepository
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.Message
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.PostStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ViewModels da Pessoa C. Estão juntos num ficheiro porque são pequenos; separem quando crescerem.

data class DashboardUiState(
    val stats: PostStats? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

/** Dashboard de estatísticas das publicações do utilizador. */
class DashboardViewModel(
    private val sessionManager: SessionManager,
    private val postRepository: PostRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val userId = sessionManager.currentSession()?.userId
            if (userId == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Faz login para veres as tuas estatísticas") }
                return@launch
            }
            try {
                _uiState.update { it.copy(stats = postRepository.getStats(userId), isLoading = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Estatísticas indisponíveis de momento") }
            }
        }
    }
}

data class ListsUiState(
    val lists: List<FavoriteList> = emptyList(),
    val selectedList: FavoriteList? = null,
    val selectedPosts: List<Post> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingPosts: Boolean = false,
    val errorMessage: String? = null,
)

/** Listas de favoritos. */
class ListsViewModel(private val listRepository: ListRepository,
                     private val postRepository: PostRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ListsUiState())
    val uiState: StateFlow<ListsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(lists = listRepository.getMyLists(), isLoading = false, errorMessage = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Listas indisponíveis de momento") }
            }
        }
    }

    fun createList(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching { listRepository.createList(name.trim()) }
            load()
        }
    }

    fun openList(list: FavoriteList){
        _uiState.update{ it.copy(selectedList = list, selectedPosts = emptyList(), isLoadingPosts = true, errorMessage = null)}

        viewModelScope.launch{
            try{
                val postIds = listRepository.getPostIdsFromList(list.id)
                val posts = postRepository.getPostsByIds(postIds)

                _uiState.update { it.copy(
                        selectedPosts = posts,
                        isLoadingPosts = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update{it.copy(isLoadingPosts = false,
                    errorMessage = "Não foi possivel carregar as publicações desta lista")}
            }
        }
    }

    fun closeList() {
        _uiState.update {
            it.copy(
                selectedList = null,
                selectedPosts = emptyList(),
                isLoadingPosts = false,
                errorMessage = null
            )
        }
    }

    fun deleteList(listId: String) {
        viewModelScope.launch {
            try {
                listRepository.deleteList(listId)
                load()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Não foi possível eliminar a lista")
                }
            }
        }
    }

    fun removePostFromList(listId: String, postId: String) {
        viewModelScope.launch {
            try {
                listRepository.removeFromList(listId, postId)

                val postIds = listRepository.getPostIdsFromList(listId)
                val posts = postRepository.getPostsByIds(postIds)

                _uiState.update {
                    it.copy(selectedPosts = posts)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Não foi possível remover a publicação")
                }
            }
        }
    }
}

data class MessagesUiState(
    val messages: List<Message> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

/** Mensagens (inclui as partilhas de publicações). */
class MessagesViewModel(private val socialRepository: SocialRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()
    //val currentUserId: String?get() = sessionManager.currentSession()?.userId

    init { load() }

    fun load() {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(messages = socialRepository.getMessages(), isLoading = false, errorMessage = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Mensagens indisponíveis de momento") }
            }
        }
    }

    fun send(toUserId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            runCatching { socialRepository.sendMessage(toUserId, text.trim()) }
            load()
        }
    }
}
