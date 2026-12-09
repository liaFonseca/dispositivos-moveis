package com.grupo.trilhos.ui.screens.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.LoadingBox
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.DashboardViewModel
import com.grupo.trilhos.viewmodel.ListsUiState
import com.grupo.trilhos.viewmodel.ListsViewModel
import com.grupo.trilhos.viewmodel.MessagesViewModel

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
    viewModel: MessagesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    
    BackScaffold("Mensagens", onBack) { padding ->
        if (state.isLoading) {
            LoadingBox(Modifier.padding(padding))
            return@BackScaffold
        }
        LazyColumn(Modifier.padding(padding)) {
            state.errorMessage?.let { item { ErrorBanner(it) } }
            if (state.messages.isEmpty()) item { Text("Ainda não tens mensagens.", Modifier.padding(16.dp)) }
            items(state.messages, key = { it.id }) { message ->
                ListItem(
                    headlineContent = { Text("@${message.fromUsername}") },
                    supportingContent = {
                        Text(if (message.sharedPostId != null) "${message.text} (publicação partilhada — toca para abrir)" else message.text)
                    },
                    modifier = Modifier.clickable(enabled = message.sharedPostId != null) {
                        message.sharedPostId?.let(onPostClick)
                    },
                )
            }
            // TODO (Pessoa C): ecrã de conversa com um utilizador + campo para enviar (viewModel.send)
        }
    }
}
