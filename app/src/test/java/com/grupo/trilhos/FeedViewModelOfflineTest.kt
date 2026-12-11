package com.grupo.trilhos

import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.NewPost
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.PostStats
import com.grupo.trilhos.model.SortOrder
import com.grupo.trilhos.viewmodel.FeedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Testa o aviso de offline do feed sem emulador: a "rede" é um Flow que o teste controla
 * e o repositório só conta quantas vezes o feed foi pedido ao servidor.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelOfflineTest {

    /** Repositório mínimo: só nos interessa saber se o feed foi atualizado. */
    private class CountingPostRepository : PostRepository {
        var refreshCalls = 0
        override fun observeFeed(): Flow<List<Post>> = flowOf(emptyList())
        override suspend fun refreshFeed(sort: SortOrder, category: Category?) { refreshCalls++ }
        override suspend fun search(query: String, category: Category?, sort: SortOrder) = emptyList<Post>()
        override suspend fun getPost(id: String): Post? = null
        override suspend fun getUserPosts(userId: String) = emptyList<Post>()
        override suspend fun getPostsByIds(ids: List<String>) = emptyList<Post>()
        override suspend fun registerView(id: String) {}
        override suspend fun publish(newPost: NewPost): Post = error("não usado")
        override suspend fun getStats(userId: String): PostStats = error("não usado")
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun semRede_mostraOfflineENaoVaiAoServidor() {
        val repo = CountingPostRepository()
        val network = MutableStateFlow(false)
        val viewModel = FeedViewModel(repo, network, flowOf(0))
        val callsAtStart = repo.refreshCalls

        assertTrue(viewModel.uiState.value.isOffline)
        viewModel.refresh()   // ex.: puxar a lista para baixo sem rede
        assertEquals(callsAtStart, repo.refreshCalls)
    }

    @Test
    fun quandoARedeVolta_atualizaSozinho() {
        val repo = CountingPostRepository()
        val network = MutableStateFlow(false)
        val viewModel = FeedViewModel(repo, network, flowOf(0))
        val callsWhileOffline = repo.refreshCalls

        network.value = true

        assertFalse(viewModel.uiState.value.isOffline)
        assertEquals(callsWhileOffline + 1, repo.refreshCalls)
    }
}
