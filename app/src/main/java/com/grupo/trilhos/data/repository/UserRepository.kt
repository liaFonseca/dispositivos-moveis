package com.grupo.trilhos.data.repository

import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.remote.api.UsersApi
import com.grupo.trilhos.data.remote.dto.UpdateProfileRequest
import com.grupo.trilhos.data.remote.toDomain
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.User
import kotlinx.coroutines.delay

/** Perfis, pesquisa de utilizadores e seguir. Dono: Pessoa A (users-service). */
interface UserRepository {
    suspend fun getUser(id: String): User
    suspend fun searchUsers(query: String): List<User>
    suspend fun follow(userId: String)
    suspend fun unfollow(userId: String)
    suspend fun updateProfile(description: String, interests: List<Category>): User
    suspend fun getFollowingUsers(): List<User>
}

class FakeUserRepository(private val sessionManager: SessionManager) : UserRepository {

    private suspend fun myId(): String? = sessionManager.currentSession()?.userId

    override suspend fun getUser(id: String): User {
        delay(200)
        val user = FakeData.users.first { it.id == id }
        val me = myId()
        val followed = me != null && FakeData.followsByUser[me]?.contains(id) == true
        return user.copy(isFollowedByMe = followed)
    }

    override suspend fun searchUsers(query: String): List<User> {
        delay(200)
        return FakeData.users.filter { it.username.contains(query.trim(), ignoreCase = true) }
    }

    override suspend fun follow(userId: String) {
        val me = myId() ?: error("É preciso login")
        FakeData.followsByUser.getOrPut(me) { mutableSetOf() }.add(userId)
    }

    override suspend fun unfollow(userId: String) {
        val me = myId() ?: error("É preciso login")
        FakeData.followsByUser[me]?.remove(userId)
    }

    override suspend fun updateProfile(description: String, interests: List<Category>): User {
        val me = myId() ?: error("É preciso login")
        val index = FakeData.users.indexOfFirst { it.id == me }
        val updated = FakeData.users[index].copy(description = description, interests = interests)
        FakeData.users[index] = updated
        return updated
    }

    override suspend fun getFollowingUsers(): List<User> {
        delay(200)

        val me = myId() ?: error("É preciso login")

        val followingIds = FakeData.followsByUser[me] ?: emptySet()

        return FakeData.users.filter { it.id in followingIds }
    }
}

class RemoteUserRepository(private val api: UsersApi) : UserRepository {
    override suspend fun getUser(id: String): User = api.getUser(id).toDomain()
    override suspend fun searchUsers(query: String): List<User> = api.searchUsers(query).map { it.toDomain() }
    override suspend fun follow(userId: String) { api.follow(userId) }
    override suspend fun unfollow(userId: String) { api.unfollow(userId) }
    override suspend fun updateProfile(description: String, interests: List<Category>): User =
        api.updateProfile(UpdateProfileRequest(description, interests.map { it.name })).toDomain()
    override suspend fun getFollowingUsers(): List<User> {
        // TODO (Pessoa A): disponibilizar um endpoint com todos os users que segue
        return emptyList()
    }
}
