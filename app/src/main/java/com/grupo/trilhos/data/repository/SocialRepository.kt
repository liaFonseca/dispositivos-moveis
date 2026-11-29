package com.grupo.trilhos.data.repository

import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.remote.api.SocialApi
import com.grupo.trilhos.data.remote.dto.SendMessageRequest
import com.grupo.trilhos.data.remote.toDomain
import com.grupo.trilhos.model.AppNotification
import com.grupo.trilhos.model.Message
import kotlinx.coroutines.delay

/** Mensagens, partilha de conteúdos e notificações. Dono: Pessoa C (social-service). */
interface SocialRepository {
    suspend fun getMessages(): List<Message>
    suspend fun sendMessage(toUserId: String, text: String)
    /** Partilhar uma publicação com outro utilizador registado = mensagem com sharedPostId. */
    suspend fun sharePost(toUserId: String, postId: String, text: String = "Vê isto!")
    suspend fun getNotificationsSince(since: Long): List<AppNotification>
}

class FakeSocialRepository(private val sessionManager: SessionManager) : SocialRepository {

    override suspend fun getMessages(): List<Message> {
        delay(200)
        val me = sessionManager.currentSession()?.userId ?: return emptyList()
        return FakeData.messages.filter { it.toUserId == me || it.fromUserId == me }.sortedByDescending { it.createdAt }
    }

    override suspend fun sendMessage(toUserId: String, text: String) = send(toUserId, text, null)

    override suspend fun sharePost(toUserId: String, postId: String, text: String) = send(toUserId, text, postId)

    private suspend fun send(toUserId: String, text: String, postId: String?) {
        val session = sessionManager.currentSession() ?: error("É preciso login")
        FakeData.messages.add(
            Message(FakeData.newId("m"), session.userId, session.username, toUserId, text, postId, System.currentTimeMillis())
        )
    }

    override suspend fun getNotificationsSince(since: Long): List<AppNotification> =
        FakeData.notifications.filter { it.createdAt > since }
}

class RemoteSocialRepository(private val api: SocialApi) : SocialRepository {
    override suspend fun getMessages(): List<Message> = api.getMessages().map { it.toDomain() }
    override suspend fun sendMessage(toUserId: String, text: String) { api.sendMessage(SendMessageRequest(toUserId, text)) }
    override suspend fun sharePost(toUserId: String, postId: String, text: String) {
        api.sendMessage(SendMessageRequest(toUserId, text, postId))
    }
    override suspend fun getNotificationsSince(since: Long): List<AppNotification> =
        api.getNotifications(since).map { it.toDomain() }
}
