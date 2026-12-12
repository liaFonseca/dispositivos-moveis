package com.grupo.trilhos.ui.screens.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grupo.trilhos.R
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.Session
import com.grupo.trilhos.ui.components.CategoryFilterRow
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.OfflineBanner
import com.grupo.trilhos.ui.components.PostCard
import com.grupo.trilhos.ui.components.SortMenu
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.FeedViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch

/** Feed principal. Dono: Pessoa B. */
@Composable
fun FeedScreen(
    session: Session?,
    onPostClick: (String) -> Unit,
    viewModel: FeedViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Refresh da tela sempre que fica visivel(depois de abrir um post ou fazer login/logout)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    // Ao mudar a ordenação/categoria a lista volta ao topo. Sem isto, como cada cartão tem key = id,
    // o LazyColumn "segue" a publicação que estava à vista até à nova posição dela na lista.
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val topo = remember { VoltarAoTopo(posts) }
    fun mudouFiltro() {
        topo.pendente = true
        scope.launch { listState.scrollToItem(0) }
    }
    // SideEffect corre depois da composição e antes de a lista ser medida: quando chega a lista nova,
    // requestScrollToItem(0) ganha à regra de seguir a publicação pela key.
    SideEffect {
        if (posts !== topo.ultimaLista) {
            if (topo.pendente) listState.requestScrollToItem(0)
            topo.pendente = false
            topo.ultimaLista = posts
        }
    }
    // Se a pessoa arrastar a lista entretanto, já não se mexe na posição dela
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { if (it is DragInteraction.Start) topo.pendente = false }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.app_name)) },   // o nome muda em res/values/strings.xml
            actions = {
                SortMenu(selected = state.sort, onSelect = { viewModel.setSort(it); mudouFiltro() })
                IconButton(onClick = viewModel::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Atualizar") }
            },
        )
        CategoryFilterRow(selected = state.category, onSelect = { viewModel.setCategory(it); mudouFiltro() })
        // Sem rede mostra o aviso de offline (em vez do erro genérico); o feed continua a vir da cache
        if (state.isOffline) OfflineBanner("Estás offline — a mostrar conteúdos guardados")
        else state.errorMessage?.let { ErrorBanner(it) }
        // Publicações feitas offline que o PublishWorker ainda não enviou
        if (state.pendingCount > 0) {
            Text(
                if (state.pendingCount == 1) "1 publicação à espera de rede para ser enviada"
                else "${state.pendingCount} publicações à espera de rede para serem enviadas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        // Puxar a lista para baixo também atualiza (além do botão ↻)
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (posts.isEmpty() && !state.isRefreshing) {
                    item {
                        Text(
                            if (state.category != null) "Ainda não há publicações em ${state.category!!.label}."
                            else "Ainda não há publicações. Sê o primeiro a publicar!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                items(posts, key = { it.id }) { post ->
                    PostCard(post = post, onClick = { onPostClick(post.id) })
                }
            }
        }
    }
}

/** Guarda se falta voltar ao topo e qual foi a última lista desenhada (não é estado: não redesenha o ecrã). */
private class VoltarAoTopo(var ultimaLista: List<Post>) {
    var pendente = false
}
