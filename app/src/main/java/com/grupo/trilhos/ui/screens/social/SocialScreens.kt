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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
    viewModel: ListsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val selectedList = state.selectedList

    if (selectedList == null){
        FavoriteLists(
            state = state,
            onBack = onBack,
            onCreateList = viewModel::createList,
            onListClick = viewModel::openList)
    } else {
        FavoriteListContent(
            state = state,
            onBack = viewModel::closeList
        )
    }

    /*BackScaffold("As minhas listas", onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newListName, { newListName = it }, label = { Text("Nova lista") }, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        viewModel.createList(newListName)
                        newListName = ""
                    }, modifier = Modifier.padding(start = 8.dp)) { Text("Criar") }
                }
                state.errorMessage?.let { ErrorBanner(it) }
            }
            items(state.lists, key = { it.id }) { list ->
                // TODO (Pessoa C): ao carregar, abrir um ecrã com as publicações desta lista
                ListItem(
                    headlineContent = { Text(list.name) },
                    supportingContent = { Text("${list.postIds.size} publicações") },
                    modifier = Modifier.clickable {
                        viewModel.openList(list)
                    }
                )
            }
        }
    }*/
}

@Composable
private fun FavoriteLists(
    state: ListsUiState,
    onBack: () -> Unit,
    onCreateList: (String) -> Unit,
    onListClick: (FavoriteList) -> Unit
) {
    var newListName by remember { mutableStateOf("") }

    BackScaffold("As minhas listas", onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
            // Criar uma nova lista
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newListName, onValueChange = { newListName = it },label = { Text("Nova lista") },modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (newListName.isNotBlank()){
                            onCreateList(newListName)
                            newListName = ""}
                        },
                        modifier = Modifier.padding(start = 8.dp)) { Text("Criar") } }
            }
            // Mensagem de erro
            state.errorMessage?.let { error -> item { ErrorBanner(error) } }

            // Carregamento
            if (state.isLoading) { item { LoadingBox() } }

            // Sem listas
            if (!state.isLoading && state.lists.isEmpty()) {
                item { Text("Ainda não tens listas de favoritos.") }
            }

            // Apresentar as listas
            items(state.lists, key = { it.id }) { list ->
                // TODO (Pessoa C): ao carregar, abrir um ecrã com as publicações desta lista
                ListItem(
                    headlineContent = { Text(list.name) },
                    supportingContent = { Text("${list.postIds.size} publicações") },
                    modifier = Modifier.clickable {
                        onListClick(list)
                    }
                )
            }
        }
    }
}

@Composable
private fun FavoriteListContent(
    state: ListsUiState,
    onBack: () -> Unit
) {
    val selectedList = state.selectedList ?: return

    BackScaffold(title = selectedList.name, onBack = onBack) { padding ->
        when {
            // A carregar publicações
            state.isLoadingPosts -> {LoadingBox(Modifier.padding(padding))}
            // Erro ao carregar
            state.errorMessage != null -> {ErrorBanner(state.errorMessage,Modifier.padding(padding))}

            // Lista vazia
            state.selectedPosts.isEmpty() -> {
                Text("Esta lista ainda não tem publicações.",
                    Modifier.padding(padding))}
            // Publicações carregadas
            else -> {
                LazyColumn(Modifier.padding(padding),contentPadding = PaddingValues(16.dp)) {
                    items(state.selectedPosts,key = { it.id }
                    ) { post ->
                        ListItem(
                            headlineContent = { Text(post.title) },
                            supportingContent = { Text(post.description) }
                        )
                    }
                }
            }
        }
    }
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
