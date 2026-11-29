package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grupo.trilhos.data.repository.AuthRepository
import com.grupo.trilhos.model.Session
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Diz a toda a app se há login (Session) ou se é visitante (null). Dono: Pessoa A. */
class SessionViewModel(private val authRepository: AuthRepository) : ViewModel() {

    val session: StateFlow<Session?> = authRepository.session
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }
}
