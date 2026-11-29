package com.grupo.trilhos

import com.grupo.trilhos.data.repository.sortedByOrder
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Exemplo de teste unitário (Lab 10): corre no PC, sem emulador.
 * Acrescentem testes dos ViewModels com repositórios falsos, como o FakeTaskRepository do lab.
 */
class SortOrderTest {

    private fun post(id: String, createdAt: Long, rating: Double, likes: Int) = Post(
        id = id, authorId = "u1", authorUsername = "andre", title = id, description = "",
        category = Category.TRILHO, type = ContentType.FOTO, photoUrl = null, latitude = null, longitude = null,
        distanceMeters = null, durationSeconds = null, createdAt = createdAt, ratingAvg = rating, likes = likes,
    )

    private val posts = listOf(
        post("antigo", createdAt = 1, rating = 5.0, likes = 0),
        post("recente", createdAt = 3, rating = 2.0, likes = 1),
        post("popular", createdAt = 2, rating = 3.0, likes = 50),
    )

    @Test
    fun recentFirst() {
        assertEquals(listOf("recente", "popular", "antigo"), posts.sortedByOrder(SortOrder.RECENT).map { it.id })
    }

    @Test
    fun bestRatedFirst() {
        assertEquals("antigo", posts.sortedByOrder(SortOrder.RATING).first().id)
    }

    @Test
    fun mostInteractionsFirst() {
        assertEquals("popular", posts.sortedByOrder(SortOrder.INTERACTIONS).first().id)
    }
}
