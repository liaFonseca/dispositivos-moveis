package com.grupo.trilhos.ui.screens.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.Message
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.LoadingBox
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.DashboardViewModel
import com.grupo.trilhos.viewmodel.ListsUiState
import com.grupo.trilhos.viewmodel.ListsViewModel
import com.grupo.trilhos.viewmodel.MessagesUiState
import com.grupo.trilhos.viewmodel.MessagesViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

// Ecrãs da Pessoa C: Dashboard, Listas de favoritos e Mensagens.

@Composable
private fun BackScaffold(title: String, onBack: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
            )
        },
        content = content,
    )
}

/** Dashboard de estatísticas (requisito obrigatório). */
@Composable
fun DashboardScreen(
    onBack: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackScaffold("As minhas estatísticas", onBack) { padding ->
        val stats = state.stats
        when {
            state.isLoading -> LoadingBox(Modifier.padding(padding))
            stats == null -> ErrorBanner(state.errorMessage ?: "Sem dados", Modifier.padding(padding))
            else -> Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Publicações", stats.totalPosts, Modifier.weight(1f))
                    StatCard("Visualizações", stats.totalViews, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Comentários", stats.totalComments, Modifier.weight(1f))
                    StatCard("Gostos", stats.totalLikes, Modifier.weight(1f))
                }
                Text("Histograma de avaliações", style = MaterialTheme.typography.titleMedium)
                val max = (stats.ratingHistogram.maxOrNull() ?: 0).coerceAtLeast(1)
                stats.ratingHistogram.forEachIndexed { stars, count ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$stars★", modifier = Modifier.width(36.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .height(18.dp),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(count.toFloat() / max)
                                    .height(18.dp)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(" $count", modifier = Modifier.width(40.dp))
                    }
                }
                // TODO (Pessoa C): mais gráficos (visualizações por publicação, evolução no tempo...)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text("$value", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Listas de favoritos com nome próprio. */
@Composable
fun ListsScreen(
    onBack: () -> Unit,
    onPostClick: (String) -> Unit,
    viewModel: ListsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val selectedList = state.selectedList

    if (selectedList == null){
        FavoriteLists(
            state = state,
            onBack = onBack,
            onCreateList = viewModel::createList,
            onListClick = viewModel::openList,
            onDeleteList = viewModel::deleteList,
        )
    } else {
        FavoriteListContent(
            state = state,
            onBack = viewModel::closeList,
            onPostClick = onPostClick,
            onRemovePost = viewModel::removePostFromList
        )
    }
}

@Composable
private fun FavoriteLists(
    state: ListsUiState,
    onBack: () -> Unit,
    onCreateList: (String) -> Unit,
    onListClick: (FavoriteList) -> Unit,
    onDeleteList: (String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var listToDelete by remember { mutableStateOf<FavoriteList?>(null) }

    BackScaffold("As minhas listas", onBack) { padding ->
        Column(Modifier.padding(padding)) {
            state.errorMessage?.let {ErrorBanner(it)}

            Box(modifier = Modifier.weight(1f, fill = false)) {
                when {
                    state.isLoading -> LoadingBox()
                    state.lists.isEmpty() -> {
                        Text("Ainda não tens listas de favoritos.", Modifier.padding(16.dp))
                    }

                    else -> {
                        LazyColumn(contentPadding = PaddingValues(16.dp)) {
                            items(state.lists, key = { it.id }) { list ->
                                ListItem(
                                    headlineContent = { Text(list.name) },
                                    supportingContent = { Text("${list.postIds.size} publicações") },
                                    modifier = Modifier.clickable { onListClick(list) },
                                    trailingContent = {
                                        IconButton(onClick = {
                                                listToDelete = list
                                                showDeleteDialog = true
                                            }
                                        ) {Icon(imageVector = Icons.Default.Delete, contentDescription = "Eliminar lista")}
                                    }
                                )
                            }
                        }
                    }
                }
            }

            ListsHeader(onAddClick = { showCreateDialog = true })
        }
    }

    if (showCreateDialog) {
        CreateListDialog(onDismiss = { showCreateDialog = false },
                        onCreate = { name -> onCreateList(name); showCreateDialog = false })
    }

    if (showDeleteDialog && listToDelete != null) {
        DeleteListDialog(
            listName = listToDelete!!.name,
            onDismiss = {showDeleteDialog = false; listToDelete = null},
            onConfirm = {listToDelete?.let { list -> onDeleteList(list.id)}
                showDeleteDialog = false
                listToDelete = null
            }
        )
    }
}

@Composable
private fun ListsHeader(onAddClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledIconButton(onClick = onAddClick) {
            Icon(imageVector = Icons.Default.Add,
                contentDescription = "Criar lista")
        }
    }
}

@Composable
private fun CreateListDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var listName by remember { mutableStateOf("") }

    AlertDialog(onDismissRequest = onDismiss,title = {Text("Criar nova lista")},
        text = {OutlinedTextField(
                value = listName,
                onValueChange = { listName = it },
                label = { Text("Nome da lista") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                enabled = listName.isNotBlank(),onClick = {onCreate(listName.trim())}
            ) {Text("Criar")}
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {Text("Cancelar")}
        }
    )
}

@Composable
private fun FavoriteListContent(
    state: ListsUiState,
    onBack: () -> Unit,
    onPostClick: (String) -> Unit,
    onRemovePost: (String, String) -> Unit
) {
    val selectedList = state.selectedList ?: return
    var postToRemove by remember { mutableStateOf<Post?>(null) }

    // Botão "voltar" do telemóvel faz o mesmo que a seta do topo: volta às listas (e não sai do ecrã todo)
    BackHandler(onBack = onBack)

    BackScaffold(title = selectedList.name, onBack = onBack) { padding ->
        when {
            // A carregar publicações
            state.isLoadingPosts -> {LoadingBox(Modifier.padding(padding))}
            // Erro ao carregar
            state.errorMessage != null -> {ErrorBanner(state.errorMessage,Modifier.padding(padding))}

            // Lista vazia
            state.selectedPosts.isEmpty() -> {
                Text(
                    "Esta lista ainda não tem publicações.",
                    modifier = Modifier.padding(padding).padding(16.dp)
                )
            }
            // Publicações carregadas
            else -> {
                LazyColumn(Modifier.padding(padding),contentPadding = PaddingValues(16.dp)) {
                    items(state.selectedPosts,key = { it.id }
                    ) { post ->
                        ListItem(
                            headlineContent = { Text(post.title) },
                            supportingContent = { Text(post.description) },
                            modifier = Modifier.clickable{ onPostClick(post.id)},
                            trailingContent = {
                                IconButton(
                                    onClick = {postToRemove = post}) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Remover publicação da lista"
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (postToRemove != null) {
        RemovePostDialog(
            postTitle = postToRemove!!.title,
            onDismiss = {
                postToRemove = null
            },
            onConfirm = {
                postToRemove?.let { post ->
                    onRemovePost(selectedList.id, post.id)
                }
                postToRemove = null
            }
        )
    }
}

@Composable
private fun DeleteListDialog(
    listName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Eliminar lista")
        },
        text = {
            Text("Tens a certeza de que queres eliminar a lista \"$listName\"?")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun RemovePostDialog(
    postTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Remover publicação")
        },
        text = {
            Text("Tens a certeza de que queres remover \"$postTitle\" desta lista?")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Remover")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/** Mensagens recebidas/enviadas, incluindo partilhas de publicações. */

@Composable
fun MessagesScreen(
    onBack: () -> Unit,
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    viewModel: MessagesViewModel = viewModel(
        factory = AppViewModelProvider.Factory
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val conversationUsers by viewModel.conversationUsers.collectAsStateWithLifecycle()

    val selectedUserId = state.selectedUserId
    var showSearch by remember { mutableStateOf(false) }

    BackHandler(enabled = showSearch && selectedUserId == null) {
        showSearch = false
        viewModel.clearUserSearch()
    }

    when {
        selectedUserId != null -> {
            ChatScreen(
                username = conversationUsers[selectedUserId] ?: "Utilizador",
                userId = selectedUserId,
                onProfileClick = onUserClick,
                messages = viewModel.getConversationMessages(selectedUserId),
                currentUserId = viewModel.currentUserId,
                isLoadingConversation = state.isLoadingConversation,
                isSending = state.isSending,
                sendError = state.sendError,
                error = state.errorMessage,
                onBack = viewModel::closeConversation,
                onSend = { text, result ->
                    viewModel.send(selectedUserId, text, result)
                },
                onClearError = viewModel::clearSendError,
                onPostClick = onPostClick,
                isLoadingOlder = state.isLoadingOlder,
                hasMoreMessages = state.hasMoreMessages,
                olderMessagesError = state.olderMessagesError,
                onLoadOlder = { viewModel.loadOlderMessages(selectedUserId) },
                onRetryLoadOlder = { viewModel.retryLoadOlderMessages(selectedUserId) },
            )
        }

        showSearch -> {
            SearchUsersScreen(
                query = state.searchQuery,
                results = state.searchResults,
                isSearching = state.isSearching,
                error = state.errorMessage,
                onQueryChange = viewModel::searchUsers,
                onUserClick = viewModel::startConversation,
                onBack = { showSearch = false; viewModel.clearUserSearch() }
            )
        }

        else -> {
            ConversationListScreen(
                state = state,
                conversationUsers = conversationUsers,
                conversationIds = viewModel.getConversationUsers(),
                onBack = onBack,
                onConversationClick = viewModel::openConversation,
                onNewConversation = { showSearch = true; viewModel.clearUserSearch() }
            )
        }
    }
}

@Composable
private fun ConversationListScreen(
    state: MessagesUiState,
    conversationUsers: Map<String, String>,
    conversationIds: List<String>,
    onBack: () -> Unit,
    onConversationClick: (String) -> Unit,
    onNewConversation: () -> Unit
) {
    BackScaffold(
        title = "Mensagens",
        onBack = onBack,
    ) { padding ->
        Column (modifier =  Modifier.fillMaxSize().padding(padding)) {
            Button(
                onClick = onNewConversation,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
            ) { Text("Nova conversa") }

            when {
                state.isLoading -> {LoadingBox()}

                state.errorMessage != null -> {ErrorBanner(state.errorMessage,)}

                conversationIds.isEmpty() -> {
                    Text(
                        text = "Ainda não tens conversas.",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(8.dp)
                ) {
                    items(
                        items = conversationIds,
                        key = { it }
                    ) { userId ->
                        val lastMessage = state.messages.firstOrNull { it.fromUserId == userId || it.toUserId == userId }
                        val username = conversationUsers[userId] ?: "Utilizador"

                        ListItem(
                            headlineContent = { Text("@$username") },
                            supportingContent = { Text(lastMessage?.text ?: "Sem mensagens") },
                            modifier = Modifier.clickable {
                                onConversationClick(userId)})
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatScreen(
    username: String,
    userId: String,
    onProfileClick: (String) -> Unit,
    messages: List<Message>,
    currentUserId: String?,
    isLoadingConversation: Boolean,
    isSending: Boolean,
    sendError: String?,
    error: String?,
    onBack: () -> Unit,
    onSend: (String, (Boolean) -> Unit) -> Unit,
    onClearError: () -> Unit,
    onPostClick: (String) -> Unit,
    isLoadingOlder: Boolean,
    hasMoreMessages: Boolean,
    olderMessagesError: String?,
    onLoadOlder: () -> Unit,
    onRetryLoadOlder: () -> Unit
) {
    var messageText by remember(userId) { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "@$username",
                        modifier = Modifier.clickable {
                            onProfileClick(userId)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isLoadingConversation) {
                LoadingBox(Modifier.weight(1f))
            } else if (error != null) {
                ErrorBanner(error, Modifier.weight(1f))
            } else {
                key(userId) {
                ChatMessageList(
                    messages = messages,
                    currentUserId = currentUserId,
                    onPostClick = onPostClick,
                    modifier = Modifier.weight(1f),
                    isLoadingOlder = isLoadingOlder,
                    hasMoreMessages = hasMoreMessages,
                    olderMessagesError = olderMessagesError,
                    onLoadOlder = onLoadOlder,
                    onRetryLoadOlder = onRetryLoadOlder
                )}
            }

            SendErrorMessage(
                error = sendError,
                onDismiss = onClearError
            )

            MessageInput(
                text = messageText,
                isSending = isSending,
                onTextChange = { messageText = it },
                onSend = {
                    onSend(messageText) { success ->
                        if (success) messageText = ""
                    }
                }
            )
        }
    }
}



@Composable
private fun ChatMessageList(
    messages: List<Message>,
    currentUserId: String?,
    isLoadingOlder: Boolean,
    hasMoreMessages: Boolean,
    olderMessagesError: String?,
    onLoadOlder: () -> Unit,
    onRetryLoadOlder: () -> Unit,
    onPostClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    // Sempre que a mensagem mais recente mudar, vai para o fundo.
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    val currentMessages by rememberUpdatedState(messages)
    val currentIsLoadingOlder by rememberUpdatedState(isLoadingOlder)
    val currentHasMoreMessages by rememberUpdatedState(hasMoreMessages)
    val currentOlderError by rememberUpdatedState(olderMessagesError)
    val currentOnLoadOlder by rememberUpdatedState(onLoadOlder)

    // As mensagens mais recentes ficam no índice 0.
    // Com reverseLayout, o índice 0 aparece no fundo do ecrã.
    val orderedMessages = remember(messages) {
        messages.sortedWith(
            compareByDescending<Message> { it.createdAt }
                .thenByDescending { it.id }
        )
    }

    // Só pede mensagens antigas quando o utilizador chega
    // efetivamente ao topo através de scroll.
    LaunchedEffect(listState) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val lastItem = layoutInfo.totalItemsCount - 1

            listState.isScrollInProgress &&
                    lastItem >= 0 &&
                    lastVisible >= lastItem
        }.distinctUntilChanged().collect { reachedTop ->

            if (
                reachedTop &&
                currentMessages.isNotEmpty() &&
                currentHasMoreMessages &&
                !currentIsLoadingOlder &&
                currentOlderError == null
            ) {
                currentOnLoadOlder()
            }
        }
    }

    if (messages.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Ainda não existem mensagens. Envia a primeira!",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = orderedMessages,
                key = { it.id }
            ) { message ->
                MessageBubble(
                    message = message,
                    isMine = message.fromUserId == currentUserId,
                    onPostClick = onPostClick
                )
            }

            // Fica no topo visual da conversa.
            item(key = "pagination_status") {
                when {
                    isLoadingOlder -> {
                        Text(
                            text = "A carregar mensagens anteriores...",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    olderMessagesError != null -> {
                        TextButton(
                            onClick = onRetryLoadOlder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Não foi possível carregar. Tentar novamente")
                        }
                    }

                    !hasMoreMessages -> {
                        Text(
                            text = "Início da conversa",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}



@Composable
private fun MessageBubble(
    message: Message,
    isMine: Boolean,
    onPostClick: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isMine) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)

                message.sharedPostId?.let { postId ->
                    TextButton(onClick = {onPostClick(postId)})
                    {Text("Abrir publicação")}
                }
            }
        }
    }
}

@Composable
private fun SendErrorMessage(
    error: String?,
    onDismiss: () -> Unit
) {
    if (error == null) return

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )

        TextButton(onClick = onDismiss) {Text("Fechar")}
    }
}

@Composable
private fun MessageInput(
    text: String,
    isSending: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text("Escreve uma mensagem...")
            },
            maxLines = 4,
            enabled = !isSending,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
        )

        Button(onClick = onSend, enabled = text.isNotBlank() && !isSending, modifier = Modifier.padding(start = 8.dp)) {
            Text(text = if (isSending) "A enviar..." else "Enviar")
        }
    }
}

@Composable
private fun SearchUsersScreen(
    query: String,
    results: List<com.grupo.trilhos.model.User>,
    isSearching: Boolean,
    error: String?,
    onQueryChange: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onBack: () -> Unit
) {
    BackScaffold(
        title = "Nova conversa",
        onBack = onBack
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Pesquisar por username...")},
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Pesquisar")
                },
                singleLine = true
            )

            if (isSearching) { LoadingBox() }

            error?.let {ErrorBanner(it)}

            if (!isSearching && query.isNotBlank() && results.isEmpty() && error == null) {
                Text("Não foram encontrados utilizadores.", modifier = Modifier.padding(top = 16.dp))
            }

            LazyColumn ( modifier = Modifier.weight(1f).fillMaxWidth() ){
                items(results, key = { it.id }) { user ->
                    ListItem(
                        headlineContent = {Text("@${user.username}")},
                        supportingContent = {Text("Iniciar conversa")},
                        modifier = Modifier.clickable {onUserClick(user.id)}
                    )
                }
            }
        }
    }
}



