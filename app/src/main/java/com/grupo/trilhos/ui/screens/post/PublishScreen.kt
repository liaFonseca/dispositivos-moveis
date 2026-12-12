package com.grupo.trilhos.ui.screens.post

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.grupo.trilhos.location.LocationHelper
import com.grupo.trilhos.location.PlaceNameResolver
import com.grupo.trilhos.media.PhotoUriFactory
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.ui.components.ErrorBanner
import com.grupo.trilhos.ui.components.OfflineBanner
import com.grupo.trilhos.util.Formatters
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.PublishViewModel
import kotlinx.coroutines.launch

/**
 * Publicar: foto ao vivo (câmara) ou da galeria + GPS + (caminhada/corrida) distância, tempo e pace.
 * Dono: Pessoa B. Usa os padrões dos Labs 8 (permissões + localização) e 9 (câmara).
 */
@Composable
fun PublishScreen(
    onPublished: () -> Unit,
    viewModel: PublishViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationHelper = remember { LocationHelper(context) }
    val placeNameResolver = remember { PlaceNameResolver(context) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // ---- Câmara (dados ao vivo) ----
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) pendingPhotoUri?.let { viewModel.onPhotoSelected(it.toString()) }
    }

    // ---- Galeria (dados guardados no telemóvel) ----
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.onPhotoSelected(it.toString()) }
    }

    // ---- GPS ----
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.onLocating()
            scope.launch {
                val location = runCatching { locationHelper.getCurrentLocation() }.getOrNull()
                if (location == null) {
                    viewModel.onLocationFailed()
                } else {
                    // Coordenadas -> nome do sítio (ex.: "Trofa, Portugal"). Sem Internet fica só com as coordenadas.
                    val name = placeNameResolver.nameFor(location.latitude, location.longitude)
                    viewModel.onLocation(location.latitude, location.longitude, name)
                }
            }
        } else {
            viewModel.onPermissionDenied("Sem permissão de localização, a publicação fica sem local. Podes ativá-la nas Definições.")
        }
    }

    LaunchedEffect(state.published) {
        if (state.published) {
            viewModel.publishedHandled()
            onPublished()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Nova publicação") })
        if (state.isOffline) OfflineBanner("Estás offline: a publicação fica guardada e é enviada quando houver rede.")
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.photoUri != null) {
                AsyncImage(
                    model = state.photoUri,
                    contentDescription = "Foto escolhida",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val uri = PhotoUriFactory.create(context)
                    pendingPhotoUri = uri
                    takePicture.launch(uri)
                }) { Text("Tirar foto") }
                OutlinedButton(onClick = {
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Galeria") }
            }

            OutlinedTextField(state.title, viewModel::onTitleChange, label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.description, viewModel::onDescriptionChange, label = { Text("Descrição") }, modifier = Modifier.fillMaxWidth())

            Text("Tipo", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ContentType.entries) { type ->
                    FilterChip(state.type == type, { viewModel.onTypeChange(type) }, label = { Text(type.label) })
                }
            }

            Text("Categoria", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Category.entries) { category ->
                    FilterChip(state.category == category, { viewModel.onCategoryChange(category) }, label = { Text(category.label) })
                }
            }

            Text("Dificuldade", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.reversed().forEach { level ->
                    FilterChip(
                        state.difficulty == level,
                        { viewModel.onDifficultyChange(level) },
                        label = { Text(level.label) })
                }
            }

            OutlinedButton(onClick = { locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                Icon(Icons.Filled.LocationOn, contentDescription = null)
                Text(
                    when {
                        state.isLocating -> " A obter localização…"
                        state.locationName != null -> " ${state.locationName}"
                        state.latitude != null -> " %.4f, %.4f".format(state.latitude, state.longitude)
                        else -> " Usar a minha localização"
                    }
                )
            }

            // Permissão recusada: explica o que acontece e dá um atalho para as Definições da app
            state.permissionMessage?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }) { Text("Abrir definições") }
            }

            // ---- Caminhada / corrida: distância + tempo -> pace calculado ----
            if (state.type.isActivity) {
                Text(if (state.type == ContentType.CORRIDA) "Corrida" else "Caminhada", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = state.distanceKm,
                    onValueChange = viewModel::onDistanceChange,
                    label = { Text("Distância (km)") },
                    placeholder = { Text("ex.: 8,2") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Tempo", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField(state.hours, viewModel::onHoursChange, "h", Modifier.weight(1f))
                    TimeField(state.minutes, viewModel::onMinutesChange, "min", Modifier.weight(1f))
                    TimeField(state.seconds, viewModel::onSecondsChange, "s", Modifier.weight(1f))
                }
                Text(
                    state.paceSecondsPerKm?.let { "⚡ Pace médio: ${Formatters.pace(it)}" }
                        ?: "O pace é calculado quando preencheres a distância e o tempo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.paceSecondsPerKm != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.errorMessage?.let { ErrorBanner(it) }
            Button(
                onClick = viewModel::publish,
                enabled = !state.isPublishing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        state.isPublishing -> "A publicar…"
                        state.isOffline -> "Guardar e publicar quando houver rede"
                        else -> "Publicar"
                    }
                )
            }
        }
    }
}

/** Campo numérico pequeno para horas, minutos ou segundos. */
@Composable
private fun TimeField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text("0") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
