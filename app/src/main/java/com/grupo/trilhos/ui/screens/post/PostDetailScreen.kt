package com.grupo.trilhos.ui.screens.post

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.grupo.trilhos.location.PlaceNameResolver
import com.grupo.trilhos.ui.components.activitySummary
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.LoadingBox
import com.grupo.trilhos.ui.components.RatingBar
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.PostDetailViewModel

/**
 * Detalhe de uma publicação.
 * Pessoa B: foto, informação, localização, passos.
 * Pessoa C: estrelas, like, listas, partilhar e comentários.
 */
@Composable
fun PostDetailScreen(
    isLoggedIn: Boolean,
    onBack: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    viewModel: PostDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    /** Nome do sítio calculado no telemóvel, para publicações antigas que não o têm guardado. */
    var resolvedPlace by remember { mutableStateOf<String?>(null) }
    var commentText by remember { mutableStateOf("") }
    var listsMenuOpen by remember { mutableStateOf(false) }
    var shareDialogOpen by remember { mutableStateOf(false) }
    var createListDialogOpen by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }

    // Depois de fazer login a partir deste ecrã, ir buscar se já dei gosto/estrelas
    LaunchedEffect(isLoggedIn) { if (isLoggedIn) viewModel.loadMine() }

    LaunchedEffect(state.post?.id) {
        val post = state.post
        if (post != null && post.locationName == null && post.latitude != null && post.longitude != null) {
            resolvedPlace = PlaceNameResolver(context).nameFor(post.latitude, post.longitude)
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.post?.title ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.isLoading) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val post = state.post
        if (post == null) {
            ErrorBanner("Publicação indisponível", Modifier.padding(padding))
            return@Scaffold
        }

        LazyColumn(Modifier.padding(padding)) {
            // ---------- Pessoa B: conteúdo ----------
            item {
                AsyncImage(
                    model = post.photoUrl,
                    contentDescription = post.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                )
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(post.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "@${post.authorUsername}",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onAuthorClick(post.authorId) },
                    )
                    Text("${post.category.label} · ${post.type.label}", style = MaterialTheme.typography.bodySmall)
                    if (post.description.isNotBlank()) Text(post.description)
                    if (post.latitude != null && post.longitude != null) {
                        // Nome do sítio (ou coordenadas, se não houver nome). Tocar abre o mapa (Google Maps, etc.)
                        val place = post.locationName ?: resolvedPlace ?: "%.4f, %.4f".format(post.latitude, post.longitude)
                        Text(
                            "📍 $place · ver no mapa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                val geo = Uri.parse("geo:${post.latitude},${post.longitude}?q=${post.latitude},${post.longitude}(${Uri.encode(post.title)})")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geo)) }
                            },
                        )
                    }
                    // Caminhada / corrida: distância, tempo e pace médio
                    activitySummary(post)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text(
                        "⭐ %.1f (%d) · ❤ %d · 👁 %d".format(post.ratingAvg, post.ratingCount, post.likes, post.views),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                HorizontalDivider()
            }

            // ---------- Pessoa C: interações ----------
            item {
                if (!isLoggedIn) {
                    TextButton(onClick = onLoginClick, modifier = Modifier.padding(8.dp)) {
                        Text("Entra para avaliar, comentar e guardar")
                    }
                } else {
                    Column(Modifier.padding(horizontal = 8.dp)) {
                        RatingBar(rating = state.mine.stars ?: 0, onRate = viewModel::rate)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            // Coração: vazio = ainda não gostei; cheio e vermelho = gostei. Carregar outra vez retira.
                            IconButton(onClick = viewModel::toggleLike) {
                                Icon(
                                    imageVector = if (state.mine.liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (state.mine.liked) "Retirar gosto" else "Gosto",
                                    tint = if (state.mine.liked) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                OutlinedButton(onClick = {
                                    viewModel.loadMyLists()
                                    listsMenuOpen = true
                                }) { Text("Guardar em lista") }
                                DropdownMenu(expanded = listsMenuOpen, onDismissRequest = { listsMenuOpen = false }) {
                                    state.myLists.forEach { list ->
                                        DropdownMenuItem(text = { Text(list.name) }, onClick = {
                                            listsMenuOpen = false
                                            viewModel.addToList(list.id)
                                        })
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null
                                                )
                                                Text("Criar nova lista")
                                            }
                                        },
                                        onClick = {
                                                listsMenuOpen = false
                                                newListName = ""
                                                createListDialogOpen = true
                                        })
                                }
                            }
                            IconButton(onClick = {
                                shareDialogOpen = true
                                viewModel.loadFollowingUsers()
                            }) {
                                Icon(Icons.Filled.Share, contentDescription = "Partilhar")
                            }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
                Text("Comentários", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
                state.commentsError?.let { ErrorBanner(it) }
            }

            items(state.comments, key = { it.id }) { comment ->
                ListItem(
                    headlineContent = { Text("@${comment.authorUsername}") },
                    supportingContent = { Text(comment.text) },
                )
            }

            if (isLoggedIn) {
                item {
                    Row(Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            placeholder = { Text("Escreve um comentário…") },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            viewModel.addComment(commentText)
                            commentText = ""
                        }) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar") }
                    }
                }
            }
        }
    }

    if (shareDialogOpen) {
        var selectedUserId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { shareDialogOpen = false },
            title = { Text("Partilhar com…") },
            text = { Column {
                if (state.followingUsers.isEmpty()) Text("Ainda não segues nenhum utilizador.")
                else {
                    LazyColumn {
                    items(state.followingUsers) {user ->
                        Row(modifier = Modifier.fillMaxWidth().clickable{selectedUserId = user.id}.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton (selected = selectedUserId == user.id,
                                        onClick = {selectedUserId = user.id })
                            Column {
                                Text(user.username)
                                Text(user.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                }
               } },
            confirmButton = {
                TextButton( enabled = selectedUserId.isNotBlank(),
                    onClick = {
                    viewModel.share(selectedUserId)
                    shareDialogOpen = false
                }) { Text("Partilhar") }
            },
            dismissButton = { TextButton(onClick = { shareDialogOpen = false }) { Text("Cancelar") } },
        )
    }

    if (createListDialogOpen) {
        AlertDialog(
            onDismissRequest = {createListDialogOpen = false},
            title = {Text("Criar nova lista")},
            text = {OutlinedTextField(value = newListName,onValueChange = { newListName = it },label = { Text("Nome da lista") },singleLine = true)},
            confirmButton = {
                TextButton(
                    enabled = newListName.isNotBlank(),
                    onClick = {
                        viewModel.createList(newListName)
                        createListDialogOpen = false
                    }
                ) {Text("Criar")}
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        createListDialogOpen = false
                    }
                ) {Text("Cancelar")}
            }
        )
    }
}
