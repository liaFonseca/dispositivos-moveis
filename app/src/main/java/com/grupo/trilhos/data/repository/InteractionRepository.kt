package com.grupo.trilhos.data.repository

import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.remote.api.InteractionsApi
import com.grupo.trilhos.data.remote.dto.CommentRequest
import com.grupo.trilhos.data.remote.dto.RatingRequest
import com.grupo.trilhos.data.remote.toDomain
import com.grupo.trilhos.model.Comment
import com.grupo.trilhos.model.MyInteraction
import kotlinx.coroutines.delay

/** Comentários, estrelas e likes. Dono: Pessoa C (interactions-service). */
interface InteractionRepository {
    suspend fun getComments(postId: String): List<Comment>
    suspend fun addComment(postId: String, text: String): Comment
    suspend fun rate(postId: String, stars: Int)
    suspend fun like(postId: String)
    suspend fun unlike(postId: String)
    /** Se o utilizador com login já deu gosto e quantas estrelas deu. */
    suspend fun getMyInteraction(postId: String): MyInteraction
}

class FakeInteractionRepository(private val sessionManager: SessionManager) : InteractionRepository {

    override suspend fun getComments(postId: String): List<Comment> {
        delay(200)
        return FakeData.comments.filter { it.postId == postId }.sortedBy { it.createdAt }
    }

    override suspend fun addComment(postId: String, text: String): Comment {
        val session = sessionManager.currentSession() ?: error("É preciso login para comentar")
        val comment = Comment(FakeData.newId("c"), postId, session.userId, session.username, text, System.currentTimeMillis())
        FakeData.comments.add(comment)
        updatePost(postId) { it.copy(commentsCount = it.commentsCount + 1) }
        return comment
    }

    override suspend fun rate(postId: String, stars: Int) {
        val session = sessionManager.currentSession() ?: error("É preciso login para avaliar")
        val postRatings = FakeData.ratings.getOrPut(postId) { mutableMapOf() }
        postRatings[session.userId] = stars.coerceIn(0, 5)
        updatePost(postId) { it.copy(ratingAvg = postRatings.values.average(), ratingCount = postRatings.size) }
    }

    override suspend fun like(postId: String) {
        val userId = sessionManager.currentSession()?.userId ?: error("É preciso login")
        if (FakeData.likes.getOrPut(postId) { mutableSetOf() }.add(userId)) {
            updatePost(postId) { it.copy(likes = it.likes + 1) }
        }
    }

    override suspend fun unlike(postId: String) {
        val userId = sessionManager.currentSession()?.userId ?: error("É preciso login")
        if (FakeData.likes[postId]?.remove(userId) == true) {
            updatePost(postId) { it.copy(likes = it.likes - 1) }
        }
    }

    override suspend fun getMyInteraction(postId: String): MyInteraction {
        val userId = sessionManager.currentSession()?.userId ?: return MyInteraction()
        return MyInteraction(
            liked = FakeData.likes[postId]?.contains(userId) == true,
            stars = FakeData.ratings[postId]?.get(userId),
        )
    }

    private fun updatePost(postId: String, change: (com.grupo.trilhos.model.Post) -> com.grupo.trilhos.model.Post) {
        val i = FakeData.posts.indexOfFirst { it.id == postId }
        if (i >= 0) FakeData.posts[i] = change(FakeData.posts[i])
    }
}

class RemoteInteractionRepository(private val api: InteractionsApi) : InteractionRepository {
    override suspend fun getComments(postId: String): List<Comment> = api.getComments(postId).map { it.toDomain() }
    override suspend fun addComment(postId: String, text: String): Comment = api.addComment(postId, CommentRequest(text)).toDomain()
    override suspend fun rate(postId: String, stars: Int) { api.rate(postId, RatingRequest(stars)) }
    override suspend fun like(postId: String) { api.like(postId) }
    override suspend fun unlike(postId: String) { api.unlike(postId) }
    override suspend fun getMyInteraction(postId: String): MyInteraction =
        api.getMyInteraction(postId).let { MyInteraction(it.liked, it.stars) }
}
