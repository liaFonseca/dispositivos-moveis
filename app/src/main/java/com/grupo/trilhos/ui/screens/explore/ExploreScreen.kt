package com.grupo.trilhos.ui.screens.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grupo.trilhos.ui.components.CategoryFilterRow
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.PostCard
import com.grupo.trilhos.ui.components.SortMenu
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.ExploreMode
import com.grupo.trilhos.viewmodel.ExploreViewModel

/** Pesquisa de conteúdos (Pessoa B) e de utilizadores (Pessoa A). */
@Composable
fun ExploreScreen(
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    viewModel: ExploreViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Explorar") })

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(if (state.mode == ExploreMode.POSTS) "Pesquisar sítios…" else "Pesquisar utilizadores…") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(state.mode == ExploreMode.POSTS, { viewModel.setMode(ExploreMode.POSTS) }, label = { Text("Publicações") })
            FilterChip(state.mode == ExploreMode.USERS, { viewModel.setMode(ExploreMode.USERS) }, label = { Text("Utilizadores") })
        }

        if (state.mode == ExploreMode.POSTS) {
            CategoryFilterRow(selected = state.category, onSelect = viewModel::setCategory)
            SortMenu(selected = state.sort, onSelect = viewModel::setSort)
        }
        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.errorMessage?.let { ErrorBanner(it) }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Mensagem quando não há nada para mostrar
            val isEmpty = if (state.mode == ExploreMode.POSTS) state.posts.isEmpty() else state.users.isEmpty()
            if (isEmpty && !state.isLoading && state.errorMessage == null) {
                item {
                    Text(
                        when {
                            state.mode == ExploreMode.USERS && state.query.isBlank() -> "Escreve um nome para procurar utilizadores."
                            state.query.isNotBlank() -> "Sem resultados para \"${state.query}\"."
                            else -> "Sem resultados."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when (state.mode) {
                ExploreMode.POSTS -> items(state.posts, key = { it.id }) { post ->
                    PostCard(post = post, onClick = { onPostClick(post.id) })
                }
                ExploreMode.USERS -> items(state.users, key = { it.id }) { user ->
                    ListItem(
                        headlineContent = { Text("@${user.username}") },
                        supportingContent = { Text(user.description) },
                        leadingContent = { Icon(Icons.Filled.Person, contentDescription = null) },
                        modifier = Modifier.clickable { onUserClick(user.id) },
                    )
                }
            }
        }
    }
}
