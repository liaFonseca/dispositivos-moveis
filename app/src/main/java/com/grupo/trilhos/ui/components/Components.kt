package com.grupo.trilhos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.grupo.trilhos.data.remote.thumbnailUrl
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.SortOrder
import com.grupo.trilhos.util.Formatters

// Componentes reutilizados por vários ecrãs. Qualquer pessoa do grupo pode acrescentar aqui.

/** "📏 8,2 km · ⏱ 2:45:30 · ⚡ 20:11 /km" para caminhadas/corridas; null para os outros tipos. */
fun activitySummary(post: Post): String? {
    if (!post.type.isActivity) return null
    val parts = listOfNotNull(
        post.distanceMeters?.let { "📏 ${Formatters.distance(it)}" },
        post.durationSeconds?.let { "⏱ ${Formatters.duration(it)}" },
        post.paceSecondsPerKm?.let { "⚡ ${Formatters.pace(it)}" },
        post.difficulty?.let { "🥾 ${it.label}" },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/**
 * true quando a rede é medida (dados móveis): as listas pedem miniaturas em vez das fotos originais.
 * É definido uma vez no MainActivity e chega a todos os PostCard sem passar por cada ecrã/ViewModel.
 */
val LocalUseThumbnails = compositionLocalOf { false }

/** Cartão de uma publicação no feed / pesquisa / perfil. Stateless: recebe dados e reporta cliques (Lab 3). */
@Composable
fun PostCard(post: Post, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Em dados móveis basta a miniatura: o cartão é pequeno e poupa MB. O detalhe mostra sempre o original.
    val photo = if (LocalUseThumbnails.current) thumbnailUrl(post.photoUrl) else post.photoUrl
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
    ) {
        AsyncImage(
            model = photo,
            contentDescription = post.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
        )
        Column(Modifier.padding(12.dp)) {
            Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "@${post.authorUsername} · ${post.category.label} · ${post.type.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            activitySummary(post)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                Text(" %.1f (%d)".format(post.ratingAvg, post.ratingCount), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFE53935), modifier = Modifier.size(16.dp))
                Text(" ${post.likes}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(12.dp))
                Text("${post.views} visualizações · ${post.commentsCount} comentários", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Filtro por categoria: "Todas" + uma chip por categoria. */
@Composable
fun CategoryFilterRow(selected: Category?, onSelect: (Category?) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Todas") })
        }
        items(Category.entries) { category ->
            FilterChip(selected = selected == category, onClick = { onSelect(category) }, label = { Text(category.label) })
        }
    }
}

/** Botão "Ordenar: ..." com menu (requisito: ordenar por data, rating, interações). */
@Composable
fun SortMenu(selected: SortOrder, onSelect: (SortOrder) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("Ordenar: ${selected.label}") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(order.label) },
                    onClick = {
                        expanded = false
                        onSelect(order)
                    },
                )
            }
        }
    }
}

/** 5 estrelas. Com [onRate] = null só mostra; com função, o utilizador pode carregar para avaliar. */
@Composable
fun RatingBar(rating: Int, onRate: ((Int) -> Unit)? = null) {
    Row {
        (1..5).forEach { star ->
            val tint = if (star <= rating) Color(0xFFFFB300) else Color.LightGray
            if (onRate != null) {
                IconButton(onClick = { onRate(star) }) {
                    Icon(Icons.Filled.Star, contentDescription = "$star estrelas", tint = tint)
                }
            } else {
                Icon(Icons.Filled.Star, contentDescription = null, tint = tint)
            }
        }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

/** Aviso discreto de erro/offline (degradação graciosa: avisa mas não bloqueia o ecrã). */
@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Text(
        message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Faixa "Estás offline" (feed, publicar…). Usa as cores de erro do tema para se destacar. */
@Composable
fun OfflineBanner(message: String = "Estás offline", modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
        Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Mostrado aos visitantes quando tentam usar algo que precisa de login. */
@Composable
fun LoginRequired(onLoginClick: () -> Unit, message: String = "Faz login para usares esta funcionalidade") {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onLoginClick) { Text("Entrar / Registar") }
    }
}
