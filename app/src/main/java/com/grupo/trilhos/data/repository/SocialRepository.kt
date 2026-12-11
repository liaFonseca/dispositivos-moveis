
package com.grupo.trilhos.data.repository

import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.remote.api.SocialApi
import com.grupo.trilhos.data.remote.dto.SendMessageRequest
import com.grupo.trilhos.data.remote.toDomain
import com.grupo.trilhos.model.AppNotification
import com.grupo.trilhos.model.Message
import kotlinx.coroutines.delay

/**
 * Mensagens, partilha de conteúdos e notificações.
 * Dono: Pessoa C (social-service).
 */
interface SocialRepository {

    suspend fun getMessages(
        otherUserId: String? = null,
        limit: Int = 100,
        beforeCreatedAt: Long? = null,
        beforeId: String? = null,
        afterCreatedAt: Long? = null,
        afterId: String? = null
    ): List<Message>

    suspend fun sendMessage(toUserId: String, text: String)

    suspend fun sharePost(
        toUserId: String,
        postId: String,
        text: String = "Vê isto!"
    )

    suspend fun getNotificationsSince(since: Long): List<AppNotification>
}

class FakeSocialRepository(
    private val sessionManager: SessionManager
) : SocialRepository {

    override suspend fun getMessages(
        otherUserId: String?,
        limit: Int,
        beforeCreatedAt: Long?,
        beforeId: String?,
        afterCreatedAt: Long?,
        afterId: String?
    ): List<Message> {

        delay(200)

        val me = sessionManager.currentSession()?.userId
            ?: return emptyList()

        val conversationMessages = FakeData.messages.filter { message ->
            if (otherUserId == null) {
                message.toUserId == me || message.fromUserId == me
            } else {
                (message.fromUserId == me && message.toUserId == otherUserId) ||
                        (message.fromUserId == otherUserId && message.toUserId == me)
            }
        }

        val safeLimit = limit.coerceIn(1, 50)

        // Mensagens posteriores ao cursor: polling.
        if (afterCreatedAt != null && afterId != null) {
            return conversationMessages
                .filter { message ->
                    message.createdAt > afterCreatedAt ||
                            (
                                    message.createdAt == afterCreatedAt &&
                                            message.id > afterId
                                    )
                }
                .sortedWith(
                    compareBy<Message> { it.createdAt }
                        .thenBy { it.id }
                )
                .take(safeLimit)
        }

        // Mensagens anteriores ao cursor: paginação.
        val filteredMessages =
            if (beforeCreatedAt != null && beforeId != null) {
                conversationMessages.filter { message ->
                    message.createdAt < beforeCreatedAt ||
                            (
                                    message.createdAt == beforeCreatedAt &&
                                            message.id < beforeId
                                    )
                }
            } else {
                conversationMessages
            }

        // Ordenação descendente para obter as mais recentes.
        return filteredMessages
            .sortedWith(
                compareByDescending<Message> { it.createdAt }
                    .thenByDescending { it.id }
            )
            .take(safeLimit)
            .asReversed()
    }

    override suspend fun sendMessage(
        toUserId: String,
        text: String
    ) {
        send(toUserId, text, null)
    }

    override suspend fun sharePost(
        toUserId: String,
        postId: String,
        text: String
    ) {
        send(toUserId, text, postId)
    }

    private suspend fun send(
        toUserId: String,
        text: String,
        postId: String?
    ) {
        val session = sessionManager.currentSession()
            ?: error("É preciso login")

        FakeData.messages.add(
            Message(
                FakeData.newId("m"),
                session.userId,
                session.username,
                toUserId,
                text,
                postId,
                System.currentTimeMillis()
            )
        )
    }

    override suspend fun getNotificationsSince(
        since: Long
    ): List<AppNotification> =
        FakeData.notifications.filter {
            it.createdAt > since
        }
}

class RemoteSocialRepository(
    private val api: SocialApi
) : SocialRepository {

    override suspend fun getMessages(
        otherUserId: String?,
        limit: Int,
        beforeCreatedAt: Long?,
        beforeId: String?,
        afterCreatedAt: Long?,
        afterId: String?
    ): List<Message> =
        api.getMessages(
            otherUserId = otherUserId,
            limit = limit,
            beforeCreatedAt = beforeCreatedAt,
            beforeId = beforeId,
            afterCreatedAt = afterCreatedAt,
            afterId = afterId
        ).map { it.toDomain() }

    override suspend fun sendMessage(
        toUserId: String,
        text: String
    ) {
        api.sendMessage(
            SendMessageRequest(toUserId, text)
        )
    }

    override suspend fun sharePost(
        toUserId: String,
        postId: String,
        text: String
    ) {
        api.sendMessage(
            SendMessageRequest(toUserId, text, postId)
        )
    }

    override suspend fun getNotificationsSince(
        since: Long
    ): List<AppNotification> =
        api.getNotifications(since).map { it.toDomain() }
}
