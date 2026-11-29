package com.grupo.trilhos.data.repository

import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.remote.api.UsersApi
import com.grupo.trilhos.data.remote.dto.LoginRequest
import com.grupo.trilhos.data.remote.dto.RegisterRequest
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Session
import com.grupo.trilhos.model.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

/** Login, registo e sessão. Dono: Pessoa A (users-service). */
interface AuthRepository {
    /** null = visitante (sem login). */
    val session: Flow<Session?>
    suspend fun login(username: String, password: String)
    suspend fun register(username: String, password: String, description: String, interests: List<Category>)
    suspend fun logout()
}

class FakeAuthRepository(private val sessionManager: SessionManager) : AuthRepository {
    override val session: Flow<Session?> = sessionManager.session

    override suspend fun login(username: String, password: String) {
        delay(300) // simula a rede
        val user = FakeData.users.firstOrNull { it.username.equals(username.trim(), ignoreCase = true) }
            ?: throw IllegalArgumentException("Utilizador não existe (dados falsos: experimenta \"andre\")")
        sessionManager.save(Session(user.id, user.username, "fake-token-${user.id}"))
    }

    override suspend fun register(username: String, password: String, description: String, interests: List<Category>) {
        delay(300)
        require(FakeData.users.none { it.username.equals(username, ignoreCase = true) }) { "Esse username já existe" }
        val user = User(FakeData.newId("u"), username.trim(), description, interests)
        FakeData.users.add(user)
        FakeData.followsByUser[user.id] = mutableSetOf()
        sessionManager.save(Session(user.id, user.username, "fake-token-${user.id}"))
    }

    override suspend fun logout() = sessionManager.clear()
}

class RemoteAuthRepository(
    private val api: UsersApi,
    private val sessionManager: SessionManager,
) : AuthRepository {
    override val session: Flow<Session?> = sessionManager.session

    override suspend fun login(username: String, password: String) {
        val response = api.login(LoginRequest(username.trim(), password))
        sessionManager.save(Session(response.user.id, response.user.username, response.token))
    }

    override suspend fun register(username: String, password: String, description: String, interests: List<Category>) {
        val response = api.register(RegisterRequest(username.trim(), password, description, interests.map { it.name }))
        sessionManager.save(Session(response.user.id, response.user.username, response.token))
    }

    override suspend fun logout() = sessionManager.clear()
}
