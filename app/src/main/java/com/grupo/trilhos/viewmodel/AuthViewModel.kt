package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.repository.AuthRepository
import com.grupo.trilhos.model.Category
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val success: Boolean = false,
)

/** Login e registo. Dono: Pessoa A. */
class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Preenche o username e a password") }
            return
        }
        execute { authRepository.login(username, password) }
    }

    fun register(username: String, password: String, description: String, interests: List<Category>) {
        if (username.isBlank() || password.length < 4) {
            _uiState.update { it.copy(errorMessage = "Username obrigatório e password com pelo menos 4 caracteres") }
            return
        }
        execute { authRepository.register(username, password, description, interests) }
    }

    private fun execute(action: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                action()
                _uiState.update { it.copy(isLoading = false, success = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Erro ao contactar o servidor") }
            }
        }
    }
}
