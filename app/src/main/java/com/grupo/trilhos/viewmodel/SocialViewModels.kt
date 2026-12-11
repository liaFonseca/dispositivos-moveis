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

    // Paginação
    val isLoadingOlder: Boolean = false,
    val hasMoreMessages: Boolean = true,
    val olderMessagesError: String? = null,

    // Conversa aberta
    val isLoadingConversation: Boolean = false,
    val conversationMessages: List<Message> = emptyList(),

    // Cursores de paginação
    val oldestMessageCreatedAt: Long? = null,
    val oldestMessageId: String? = null,
    val latestMessageCreatedAt: Long? = null,
    val latestMessageId: String? = null,
)

/** Mensagens (inclui as partilhas de publicações). */
class MessagesViewModel(
    private val socialRepository: SocialRepository,
    private val sessionManager: SessionManager,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()

    var currentUserId: String? = null

    private val _conversationUsers =
        MutableStateFlow<Map<String, String>>(emptyMap())

    val conversationUsers: StateFlow<Map<String, String>> =
        _conversationUsers.asStateFlow()

    private var refreshJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val session = sessionManager.currentSession()
            currentUserId = session?.userId

            // Atualiza a lista de conversas de 3 em 3 segundos.
            while (isActive) {
                refreshConversationList()
                delay(3000)
            }
        }
    }

    // ---------------------------------------------------------
    // Lista de conversas
    // ---------------------------------------------------------

    fun load() {
        viewModelScope.launch {
            refreshConversationList()
        }
    }

    private suspend fun refreshConversationList() {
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
                if (it.fromUserId == currentUserId) {
                    it.toUserId
                } else {
                    it.fromUserId
                }
            }.distinct()

            val names = userIds.mapNotNull { id ->
                runCatching {
                    id to userRepository.getUser(id).username
                }.getOrNull()
            }.toMap()

            _conversationUsers.value = names

        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Mensagens indisponíveis de momento"
                )
            }
        }
    }

    // ---------------------------------------------------------
    // Abrir conversa e carregar mensagens iniciais
    // ---------------------------------------------------------

    fun openConversation(userId: String) {
        refreshJob?.cancel()
        refreshJob = null

        _uiState.update {
            it.copy(
                selectedUserId = userId,
                conversationMessages = emptyList(),

                oldestMessageCreatedAt = null,
                oldestMessageId = null,
                latestMessageCreatedAt = null,
                latestMessageId = null,

                isLoadingConversation = true,
                isLoadingOlder = false,
                hasMoreMessages = true,
                olderMessagesError = null,
                errorMessage = null
            )
        }

        refreshJob = viewModelScope.launch {
            try {
                // Carrega apenas as últimas 15 mensagens.
                val latest = socialRepository.getMessages(
                    otherUserId = userId,
                    limit = 15
                )

                _uiState.update { state ->
                    if (state.selectedUserId != userId) {
                        state
                    } else {
                        val ordered = mergeMessages(
                            emptyList(),
                            latest
                        )

                        state.copy(
                            conversationMessages = ordered,

                            oldestMessageCreatedAt =
                                ordered.firstOrNull()?.createdAt,
                            oldestMessageId =
                                ordered.firstOrNull()?.id,

                            latestMessageCreatedAt =
                                ordered.lastOrNull()?.createdAt,
                            latestMessageId =
                                ordered.lastOrNull()?.id,

                            isLoadingConversation = false,
                            hasMoreMessages = latest.size == 15,
                            errorMessage = null
                        )
                    }
                }

            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.selectedUserId != userId) {
                        state
                    } else {
                        state.copy(
                            isLoadingConversation = false,
                            errorMessage =
                                "Não foi possível carregar as mensagens."
                        )
                    }
                }

                return@launch
            }

            // POLLING: verifica novas mensagens de 3 em 3 segundos.
            while (isActive) {
                delay(3000)

                if (_uiState.value.selectedUserId != userId) {
                    break
                }

                try {
                    refreshConversationMessages(userId)
                } catch (e: Exception) {
                    // Uma falha temporária não interrompe o polling.
                }
            }
        }
    }

    // ---------------------------------------------------------
    // Atualizar mensagens da conversa
    // ---------------------------------------------------------

    private suspend fun refreshConversationMessages(userId: String) {
        val state = _uiState.value

        if (state.selectedUserId != userId) return

        val latestDate = state.latestMessageCreatedAt
        val latestId = state.latestMessageId

        val newMessages = if (latestDate != null && latestId != null) {
            // Já existem mensagens: procura apenas as posteriores.
            socialRepository.getMessages(
                otherUserId = userId,
                limit = 15,
                afterCreatedAt = latestDate,
                afterId = latestId
            )
        } else {
            // Conversa vazia: procura as primeiras mensagens.
            socialRepository.getMessages(
                otherUserId = userId,
                limit = 15
            )
        }

        if (newMessages.isEmpty()) return

        _uiState.update { current ->
            if (current.selectedUserId != userId) {
                current
            } else {
                val ordered = mergeMessages(
                    current.conversationMessages,
                    newMessages
                )

                val oldest = ordered.firstOrNull()
                val newest = ordered.lastOrNull()

                current.copy(
                    conversationMessages = ordered,

                    // Só define o cursor antigo se ainda não existir.
                    oldestMessageCreatedAt =
                        current.oldestMessageCreatedAt ?: oldest?.createdAt,
                    oldestMessageId =
                        current.oldestMessageId ?: oldest?.id,

                    latestMessageCreatedAt = newest?.createdAt,
                    latestMessageId = newest?.id
                )
            }
        }
    }

    // ---------------------------------------------------------
    // Fechar conversa
    // ---------------------------------------------------------

    fun closeConversation() {
        refreshJob?.cancel()
        refreshJob = null

        _uiState.update {
            it.copy(
                selectedUserId = null,
                conversationMessages = emptyList(),

                isLoadingConversation = false,
                isLoadingOlder = false,
                hasMoreMessages = true,
                olderMessagesError = null,
                errorMessage = null,

                oldestMessageCreatedAt = null,
                oldestMessageId = null,
                latestMessageCreatedAt = null,
                latestMessageId = null
            )
        }
    }

    override fun onCleared() {
        refreshJob?.cancel()
        searchJob?.cancel()
        super.onCleared()
    }

    // ---------------------------------------------------------
    // Obter mensagens de uma conversa
    // ---------------------------------------------------------

    fun getConversationMessages(userId: String): List<Message> {
        val state = _uiState.value

        if (state.selectedUserId != userId) {
            return emptyList()
        }

        return state.conversationMessages.filter { message ->
            message.fromUserId == userId ||
                    message.toUserId == userId
        }
    }

    fun getConversationUsers(): List<String> {
        val myId = currentUserId ?: return emptyList()

        return _uiState.value.messages
            .map { message ->
                if (message.fromUserId == myId) {
                    message.toUserId
                } else {
                    message.fromUserId
                }
            }
            .distinct()
    }

    // ---------------------------------------------------------
    // Enviar mensagens
    // ---------------------------------------------------------

    fun clearSendError() {
        _uiState.update {
            it.copy(sendError = null)
        }
    }

    fun send(
        toUserId: String,
        text: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        val trimmedText = text.trim()

        if (trimmedText.isBlank() || _uiState.value.isSending) {
            onResult(false)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSending = true,
                    sendError = null
                )
            }

            try {
                socialRepository.sendMessage(
                    toUserId,
                    trimmedText
                )

                _uiState.update {
                    it.copy(
                        isSending = false,
                        sendError = null
                    )
                }

                onResult(true)

                // Atualiza imediatamente as mensagens da conversa.
                if (_uiState.value.selectedUserId == toUserId) {
                    try {
                        refreshConversationMessages(toUserId)
                    } catch (e: Exception) {
                        // O envio já foi concluído.
                    }
                }

                // Atualiza a lista de conversas e as pré-visualizações.
                load()

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSending = false,
                        sendError =
                            "Não foi possível enviar a mensagem. Tenta novamente."
                    )
                }

                onResult(false)
            }
        }
    }

    // ---------------------------------------------------------
    // Pesquisa de utilizadores
    // ---------------------------------------------------------

    fun searchUsers(query: String) {
        _uiState.update {
            it.copy(
                searchQuery = query,
                errorMessage = null
            )
        }

        searchJob?.cancel()

        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    isSearching = false
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(300)

            _uiState.update {
                it.copy(
                    isSearching = true,
                    errorMessage = null
                )
            }

            try {
                val users = userRepository.searchUsers(query.trim())
                    .filter { it.id != currentUserId }

                _uiState.update { state ->
                    if (state.searchQuery != query) {
                        state
                    } else {
                        state.copy(
                            searchResults = users,
                            isSearching = false,
                            errorMessage = null
                        )
                    }
                }

            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.searchQuery != query) {
                        state
                    } else {
                        state.copy(
                            isSearching = false,
                            errorMessage =
                                "Não foi possível pesquisar utilizadores."
                        )
                    }
                }
            }
        }
    }

    fun startConversation(userId: String) {
        val user = _uiState.value.searchResults
            .firstOrNull { it.id == userId }

        if (user != null) {
            _conversationUsers.update {
                it + (user.id to user.username)
            }
        }

        _uiState.update {
            it.copy(
                selectedUserId = userId,
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false,
                errorMessage = null
            )
        }

        openConversation(userId)
    }

    fun clearUserSearch() {
        searchJob?.cancel()

        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false,
                errorMessage = null
            )
        }
    }

    // ---------------------------------------------------------
    // Combinar mensagens sem duplicados
    // ---------------------------------------------------------

    private fun mergeMessages(
        existing: List<Message>,
        incoming: List<Message>
    ): List<Message> =
        (existing + incoming)
            .distinctBy { it.id }
            .sortedWith(
                compareBy<Message> { it.createdAt }
                    .thenBy { it.id }
            )

    // ---------------------------------------------------------
    // Carregar mensagens anteriores
    // ---------------------------------------------------------

    fun retryLoadOlderMessages(userId: String) {
        _uiState.update {
            it.copy(olderMessagesError = null)
        }

        loadOlderMessages(userId)
    }

    fun loadOlderMessages(userId: String) {
        val state = _uiState.value

        if (
            state.isLoadingOlder ||
            !state.hasMoreMessages ||
            state.selectedUserId != userId
        ) {
            return
        }

        val oldestDate = state.oldestMessageCreatedAt
        val oldestId = state.oldestMessageId

        if (oldestDate == null || oldestId == null) {
            _uiState.update {
                it.copy(hasMoreMessages = false)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingOlder = true,
                    olderMessagesError = null
                )
            }

            try {
                val olderMessages = socialRepository.getMessages(
                    otherUserId = userId,
                    limit = 15,
                    beforeCreatedAt = oldestDate,
                    beforeId = oldestId
                )

                _uiState.update { current ->
                    if (current.selectedUserId != userId) {
                        current
                    } else {
                        val ordered = mergeMessages(
                            current.conversationMessages,
                            olderMessages
                        )

                        val oldest = ordered.firstOrNull()

                        current.copy(
                            conversationMessages = ordered,

                            oldestMessageCreatedAt = oldest?.createdAt,
                            oldestMessageId = oldest?.id,

                            isLoadingOlder = false,
                            hasMoreMessages = olderMessages.size == 15,
                            olderMessagesError = null
                        )
                    }
                }

            } catch (e: Exception) {
                _uiState.update { current ->
                    if (current.selectedUserId != userId) {
                        current
                    } else {
                        current.copy(
                            isLoadingOlder = false,
                            olderMessagesError =
                                "Não foi possível carregar mensagens anteriores."
                        )
                    }
                }
            }
        }
    }
}
