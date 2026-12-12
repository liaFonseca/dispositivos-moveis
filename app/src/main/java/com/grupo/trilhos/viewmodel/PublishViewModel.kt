package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.local.PendingPostQueue
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.model.NewPost
import com.grupo.trilhos.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class PublishUiState(
    val title: String = "",
    val description: String = "",
    val category: Category = Category.NATUREZA,
    val type: ContentType = ContentType.FOTO,
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String? = null,
    val isLocating: Boolean = false,
    /** Aviso quando a pessoa recusa a permissão de localização. */
    val permissionMessage: String? = null,
    // ---- Caminhada / corrida (texto tal como a pessoa escreve nos campos) ----
    val distanceKm: String = "",
    val hours: String = "",
    val minutes: String = "",
    val seconds: String = "",
    val difficulty: Difficulty = Difficulty.FACIL,
    val isPublishing: Boolean = false,
    val published: Boolean = false,
    val errorMessage: String? = null,
    /** Sem Internet a publicação vai para a fila (PendingPostQueue) em vez de ir logo para o servidor. */
    val isOffline: Boolean = false,
) {
    /** Distância em metros, ou null se o campo estiver vazio/inválido. Aceita "8,2" e "8.2". */
    val distanceMeters: Double?
        get() = distanceKm.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.times(1000)

    /** Tempo total em segundos, ou null se não foi preenchido. */
    val durationSeconds: Int?
        get() {
            val total = (hours.toIntOrNull() ?: 0) * 3600 + (minutes.toIntOrNull() ?: 0) * 60 + (seconds.toIntOrNull() ?: 0)
            return total.takeIf { it > 0 }
        }

    /** Pace médio calculado automaticamente (segundos por km), ex.: 275 = 4:35 /km. */
    val paceSecondsPerKm: Int?
        get() = Formatters.paceSecondsPerKm(distanceMeters, durationSeconds)
}

/**
 * Formulário de publicação: foto (câmara ou galeria), GPS e, para caminhadas/corridas,
 * distância + tempo (o pace é calculado). Dono: Pessoa B.
 */
class PublishViewModel(
    private val postRepository: PostRepository,
    private val pendingPostQueue: PendingPostQueue,
    isOnline: Flow<Boolean>,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublishUiState())
    val uiState: StateFlow<PublishUiState> = _uiState.asStateFlow()

    init {
        // Acompanha a rede enquanto o ecrã está aberto (o formulário mantém-se preenchido)
        viewModelScope.launch {
            isOnline.collect { online -> _uiState.update { it.copy(isOffline = !online) } }
        }
    }

    fun onTitleChange(value: String) = _uiState.update { it.copy(title = value) }
    fun onDescriptionChange(value: String) = _uiState.update { it.copy(description = value) }
    fun onCategoryChange(value: Category) = _uiState.update { it.copy(category = value) }
    fun onTypeChange(value: ContentType) = _uiState.update { it.copy(type = value) }
    fun onPhotoSelected(uri: String) = _uiState.update { it.copy(photoUri = uri) }

    fun onLocating() = _uiState.update { it.copy(isLocating = true, permissionMessage = null) }
    fun onLocation(latitude: Double, longitude: Double, placeName: String?) = _uiState.update {
        it.copy(latitude = latitude, longitude = longitude, locationName = placeName, isLocating = false)
    }
    fun onLocationFailed() = _uiState.update { it.copy(isLocating = false, permissionMessage = "Não foi possível obter a localização. O GPS está ligado?") }
    fun onPermissionDenied(message: String) = _uiState.update { it.copy(isLocating = false, permissionMessage = message) }

    // Campos da atividade: só aceitam números (a distância aceita também vírgula/ponto)
    fun onDistanceChange(value: String) = _uiState.update { it.copy(distanceKm = value.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(6)) }
    fun onHoursChange(value: String) = _uiState.update { it.copy(hours = value.filter(Char::isDigit).take(2)) }
    fun onMinutesChange(value: String) = _uiState.update { it.copy(minutes = value.filter(Char::isDigit).take(2)) }
    fun onSecondsChange(value: String) = _uiState.update { it.copy(seconds = value.filter(Char::isDigit).take(2)) }

    fun onDifficultyChange(value: Difficulty) = _uiState.update { it.copy(difficulty = value) }

    fun publish() {
        val s = _uiState.value
        val error = when {
            s.title.isBlank() -> "Dá um título à publicação"
            s.photoUri == null -> "Tira ou escolhe uma foto"
            s.type.isActivity && s.distanceMeters == null -> "Indica a distância em km (ex.: 8,2)"
            s.type.isActivity && s.durationSeconds == null -> "Indica quanto tempo demoraste"
            s.type.isActivity && ((s.minutes.toIntOrNull() ?: 0) > 59 || (s.seconds.toIntOrNull() ?: 0) > 59) ->
                "Os minutos e os segundos vão de 0 a 59"
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return
        }
        val newPost = NewPost(
            title = s.title.trim(),
            description = s.description.trim(),
            category = s.category,
            type = s.type,
            localPhotoUri = s.photoUri,
            latitude = s.latitude,
            longitude = s.longitude,
            locationName = s.locationName,
            // Só guarda distância/tempo se for caminhada ou corrida
            distanceMeters = if (s.type.isActivity) s.distanceMeters else null,
            durationSeconds = if (s.type.isActivity) s.durationSeconds else null,
            difficulty = if (s.type.isActivity) s.difficulty else null,
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isPublishing = true, errorMessage = null) }
            try {
                if (s.isOffline) {
                    // Sem rede: fica na fila e o WorkManager envia quando a rede voltar
                    pendingPostQueue.add(newPost)
                } else {
                    try {
                        postRepository.publish(newPost)
                    } catch (e: IOException) {
                        // Havia rede mas a ligação falhou a meio (ex.: servidor inacessível): também vai para a fila
                        pendingPostQueue.add(newPost)
                    }
                }
                // Limpa o formulário mas mantém o estado da rede que já sabíamos
                _uiState.value = PublishUiState(published = true, isOffline = _uiState.value.isOffline)
            } catch (e: Exception) {
                _uiState.update { it.copy(isPublishing = false, errorMessage = "Não foi possível publicar: ${e.message}") }
            }
        }
    }

    fun publishedHandled() = _uiState.update { it.copy(published = false) }
}
