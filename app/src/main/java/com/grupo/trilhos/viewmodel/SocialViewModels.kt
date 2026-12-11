package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.repository.ListRepository
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.data.repository.SocialRepository
import com.grupo.trilhos.data.repository.UserRepository
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.Message
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.PostStats
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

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
        // Volta a pedir as listas ao servidor: se se removeram publicações, o contador "N publicações" fica certo
        load()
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
    val selectedUserId: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSending: Boolean = false,
    val sendError: String? = null,
    // Pesquisa de utilizadores
    val searchQuery: String = "",
    val searchResults: List<com.grupo.trilhos.model.User> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null
)

/** Mensagens (inclui as partilhas de publicações). */
class MessagesViewModel(private val socialRepository: SocialRepository,
                        private val sessionManager: SessionManager,
                        private val userRepository: UserRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()
    var currentUserId: String? = null
    private val _conversationUsers = MutableStateFlow<Map<String, String>>(emptyMap())
    val conversationUsers: StateFlow<Map<String, String>> = _conversationUsers.asStateFlow()

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            val session = sessionManager.currentSession()
            currentUserId = session?.userId
            load()
        }
    }

    fun load() {
        viewModelScope.launch {
            try {
                val messages = socialRepository.getMessages()

                _uiState.update {
                    it.copy(
                        messages = messages,
                        isLoading = false,
                        errorMessage = null
                    )
                }

                val userIds = messages.map {
                    if (it.fromUserId == currentUserId) it.toUserId
                    else it.fromUserId
                }.distinct()

                val names = userIds.mapNotNull { id ->
                    runCatching { id to userRepository.getUser(id).username }
                        .getOrNull()
                }.toMap()

                _conversationUsers.value = names

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Mensagens indisponíveis de momento")
                }
            }
        }
    }

    fun openConversation(userId: String) {
        _uiState.update { it.copy(selectedUserId = userId) }
        refreshJob?.cancel()

        refreshJob = viewModelScope.launch {

            while (isActive &&
                _uiState.value.selectedUserId == userId) {

                try {

                    val messages =
                        socialRepository.getMessages()

                    _uiState.update {
                        it.copy(messages = messages)
                    }

                    loadConversationUsers()

                } catch (_: Exception) {
                }

                delay(3000)
            }
        }
    }

    fun closeConversation() {
        refreshJob?.cancel()
        _uiState.update { it.copy(selectedUserId = null) }
    }

    override fun onCleared() {
        refreshJob?.cancel()
        super.onCleared()
    }

    fun getConversationMessages(userId: String): List<Message> {
        val myId = currentUserId ?: return emptyList()

        return _uiState.value.messages.filter { message ->
            (message.fromUserId == myId && message.toUserId == userId) ||
                    (message.fromUserId == userId && message.toUserId == myId)
        }.sortedBy { it.createdAt }
    }


    fun getConversationUsers(): List<String> {
        val myId = currentUserId ?: return emptyList()

        return _uiState.value.messages
            .map { message ->
                if (message.fromUserId == myId) message.toUserId
                else message.fromUserId
            }
            .distinct()
    }

    fun clearSendError() {
        _uiState.update {
            it.copy(sendError = null)
        }
    }

    /*fun send(toUserId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            runCatching { socialRepository.sendMessage(toUserId, text.trim()) }
            load()
        }
    }*/

    private suspend fun loadConversationUsers() {
        val userIds = getConversationUsers()

        val names = userIds.mapNotNull { id ->
            runCatching {
                id to userRepository.getUser(id).username
            }.getOrNull()
        }.toMap()

        _conversationUsers.value = names
    }

    fun send(toUserId: String, text: String, onResult: (Boolean) -> Unit = {}) {
        val trimmedText = text.trim()

        if (trimmedText.isBlank()) {
            onResult(false)
            return
        }

        if (_uiState.value.isSending) {
            onResult(false)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSending = true, sendError = null)
            }

            try {
                // Primeiro enviamos a mensagem.
                socialRepository.sendMessage(toUserId, trimmedText)

                // O envio foi aceite. Não o consideramos falhado
                // apenas porque a atualização da lista possa falhar.
                _uiState.update {
                    it.copy(isSending = false, sendError = null)
                }

                onResult(true)

                // Atualizamos as mensagens separadamente.
                try {
                    val messages = socialRepository.getMessages()

                    _uiState.update { it.copy(messages = messages) }
                    loadConversationUsers()

                } catch (e: Exception) {
                    // A mensagem já foi enviada.
                    // Uma falha de atualização não invalida o envio.
                }

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSending = false,
                        sendError = "Não foi possível enviar a mensagem. Tenta novamente."
                    )
                }

                onResult(false)
            }
        }
    }

    fun searchUsers(query: String) {
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchError = null
            )
        }

        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    isSearching = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchError = null) }

            try {
                val myId = currentUserId
                val users = userRepository.searchUsers(query.trim()).filter { it.id != myId }

                _uiState.update {
                    it.copy(
                        searchResults = users,
                        isSearching = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchError = "Não foi possível pesquisar utilizadores."
                    )
                }
            }
        }
    }

    fun startConversation(userId: String) {
        val user = _uiState.value.searchResults.firstOrNull { it.id == userId }

        if (user != null) {
            _conversationUsers.update { it + (user.id to user.username) }
        }

        _uiState.update {
            it.copy(
                selectedUserId = userId,
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false,
                searchError = null
            )
        }
    }

    fun clearUserSearch() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false,
                searchError = null
            )
        }
    }
}

