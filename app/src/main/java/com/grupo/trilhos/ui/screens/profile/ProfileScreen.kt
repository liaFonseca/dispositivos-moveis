package com.grupo.trilhos.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grupo.trilhos.model.Session
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.LoadingBox
import com.grupo.trilhos.ui.components.LoginRequired
import com.grupo.trilhos.ui.components.PostCard
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.ProfileViewModel

/** Perfil (o meu ou de outro utilizador). Dono: Pessoa A. */
@Composable
fun ProfileScreen(
    session: Session?,
    onPostClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onDashboardClick: () -> Unit,
    onListsClick: () -> Unit,
    onMessagesClick: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Recarrega quando muda o login (ex.: visitante que acabou de entrar)
    LaunchedEffect(session?.userId) { viewModel.load() }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Perfil") },
                    navigationIcon = {
                        if (!(viewModel.requestedId == "me")){
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar"
                                )
                            }
                        }
                    })   // o @username já aparece em grande no cabeçalho

        when {
            state.isLoading -> LoadingBox()
            state.user == null && !state.isLoggedIn -> LoginRequired(onLoginClick, "Entra para veres o teu perfil")
            state.user == null -> ErrorBanner(state.errorMessage ?: "Perfil indisponível")
            else -> {
                val user = state.user!!
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Text("@${user.username}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(user.description)
                        Text(
                            "${user.followers} seguidores · ${user.following} a seguir · ${state.posts.size} publicações",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (user.interests.isNotEmpty()) {
                            Text("Interesses: " + user.interests.joinToString { it.label }, style = MaterialTheme.typography.bodySmall)
                        }
                        state.errorMessage?.let { ErrorBanner(it) }
                    }
                    item {
                        if (state.isMe) {
                            // O meu perfil: atalhos para as funcionalidades da Pessoa C + logout
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onDashboardClick) { Text("Estatísticas") }
                                OutlinedButton(onClick = onListsClick) { Text("Listas") }
                                OutlinedButton(onClick = onMessagesClick) { Text("Mensagens") }
                            }
                            TextButton(onClick = onLogout) { Text("Terminar sessão") }
                        } else if (state.isLoggedIn) {
                            Button(onClick = viewModel::toggleFollow) {
                                Text(if (user.isFollowedByMe) "A seguir ✓" else "Seguir")
                            }
                        }
                    }
                    item { Text("Publicações", style = MaterialTheme.typography.titleMedium) }
                    items(state.posts, key = { it.id }) { post ->
                        PostCard(post = post, onClick = { onPostClick(post.id) })
                    }
                }
            }
        }
    }
}
