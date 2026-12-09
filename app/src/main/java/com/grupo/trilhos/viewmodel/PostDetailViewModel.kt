package com.grupo.trilhos.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.repository.InteractionRepository
import com.grupo.trilhos.data.repository.ListRepository
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.data.repository.SocialRepository
import com.grupo.trilhos.data.repository.UserRepository
import com.grupo.trilhos.model.Comment
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.MyInteraction
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostDetailUiState(
    val post: Post? = null,
    val comments: List<Comment> = emptyList(),
    val myLists: List<FavoriteList> = emptyList(),
    val followingUsers: List<User> = emptyList(),
    /** Se eu já dei gosto / quantas estrelas dei (para pintar o coração e as estrelas). */
    val mine: MyInteraction = MyInteraction(),
    val isLoading: Boolean = true,
    /** null = comentários disponíveis; texto = o interactions-service falhou (degradação graciosa). */
    val commentsError: String? = null,
    val message: String? = null,   // mensagens rápidas (Snackbar): "Adicionado à lista", etc.
)

/**
 * Detalhe de uma publicação.
 * Pessoa B: carregar o post e registar a visualização.
 * Pessoa C: comentários, estrelas, likes, listas e partilhar.
 */
class PostDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val postRepository: PostRepository,
    private val interactionRepository: InteractionRepository,
    private val listRepository: ListRepository,
    private val socialRepository: SocialRepository,
    private val userRepository: UserRepository,
) : ViewModel() {

    /** Vem da rota "post/{postId}" (Lab 4: passar só o id, não o objeto inteiro). */
    private val postId: String = checkNotNull(savedStateHandle["postId"])

    private val _uiState = MutableStateFlow(PostDetailUiState())
    val uiState: StateFlow<PostDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            // 1.º regista a visualização (o servidor só conta 1 por utilizador)...
            runCatching { postRepository.registerView(postId) }
            // 2.º ...e só depois lê a publicação, para o número já vir atualizado
            val post = try {
                postRepository.getPost(postId)
            } catch (e: Exception) {
                null
            }
            _uiState.update { it.copy(post = post, isLoading = false) }
            loadMine()
            loadComments()
        }
    }

    /** Volta a perguntar se já dei gosto/estrelas (ex.: depois de fazer login a partir deste ecrã). */
    fun loadMine() {
        viewModelScope.launch {
            runCatching { interactionRepository.getMyInteraction(postId) }
                .onSuccess { mine -> _uiState.update { it.copy(mine = mine) } }
        }
    }

    private suspend fun loadComments() {
        try {
            val comments = interactionRepository.getComments(postId)
            _uiState.update { it.copy(comments = comments, commentsError = null) }
        } catch (e: Exception) {
            _uiState.update { it.copy(commentsError = "Comentários indisponíveis de momento") }
        }
    }

    fun addComment(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            try {
                interactionRepository.addComment(postId, text.trim())
                loadComments()
            } catch (e: Exception) {
                showMessage("Não foi possível comentar")
            }
        }
    }

    fun rate(stars: Int) {
        _uiState.update { it.copy(mine = it.mine.copy(stars = stars)) }
        action("Avaliação guardada") { interactionRepository.rate(postId, stars) }
    }

    /** Coração: carregar uma vez dá gosto, carregar outra vez retira o gosto. */
    fun toggleLike() {
        val wasLiked = _uiState.value.mine.liked
        val delta = if (wasLiked) -1 else 1
        // Atualiza logo o coração e o contador (resposta imediata); se o servidor falhar, volta atrás
        _uiState.update { it.copy(mine = it.mine.copy(liked = !wasLiked), post = it.post?.let { p -> p.copy(likes = p.likes + delta) }) }
        viewModelScope.launch {
            try {
                if (wasLiked) interactionRepository.unlike(postId) else interactionRepository.like(postId)
            } catch (e: Exception) {
                _uiState.update { it.copy(mine = it.mine.copy(liked = wasLiked), post = it.post?.let { p -> p.copy(likes = p.likes - delta) }) }
                showMessage("Não foi possível guardar o gosto")
            }
        }
    }

    fun createList(name: String) {
        if (name.isBlank()) return

        viewModelScope.launch {
            try {
                val newList = listRepository.createList(name.trim())

                listRepository.addToList(newList.id, postId)

                val lists = listRepository.getMyLists()
                _uiState.update { it.copy(myLists = lists) }

                showMessage("Lista criada e publicação guardada!")
            } catch (e: Exception) {
                showMessage("Não foi possível criar a lista")
            }
        }
    }

    fun loadMyLists() {
        viewModelScope.launch {
            runCatching { listRepository.getMyLists() }.onSuccess { lists -> _uiState.update { it.copy(myLists = lists) } }
        }
    }

    fun addToList(listId: String) = action("Adicionado à lista") { listRepository.addToList(listId, postId) }

    fun share(toUserId: String) = action("Publicação partilhada") { socialRepository.sharePost(toUserId, postId) }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    private fun action(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                val updated = runCatching { postRepository.getPost(postId) }.getOrNull()
                if (updated != null) _uiState.update { it.copy(post = updated) }
                showMessage(successMessage)
            } catch (e: Exception) {
                showMessage(e.message ?: "Erro")
            }
        }
    }

    private fun showMessage(text: String) = _uiState.update { it.copy(message = text) }

    fun loadFollowingUsers() {
        viewModelScope.launch {
            runCatching {
                userRepository.getFollowingUsers()
            }.onSuccess { users ->
                _uiState.update {
                    it.copy(followingUsers = users)
                }
            }.onFailure {
                showMessage("Não foi possível carregar os utilizadores")
            }
        }
    }
}
