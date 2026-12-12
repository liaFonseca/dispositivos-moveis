package com.grupo.trilhos.data.repository

import android.content.Context
import android.net.Uri
import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.local.PostDao
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.local.toDomain
import com.grupo.trilhos.data.local.toEntity
import com.grupo.trilhos.data.remote.api.MediaApi
import com.grupo.trilhos.data.remote.api.PostsApi
import com.grupo.trilhos.data.remote.dto.CreatePostRequest
import com.grupo.trilhos.data.remote.dto.PostsByIdsRequest
import com.grupo.trilhos.data.remote.toDomain
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.model.NewPost
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.PostStats
import com.grupo.trilhos.model.SortOrder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Publicações, feed, pesquisa e estatísticas. Dono: Pessoa B (posts-service + media-service). */
interface PostRepository {
    /** Feed guardado localmente (funciona offline). Atualiza-se com [refreshFeed]. */
    fun observeFeed(): Flow<List<Post>>
    suspend fun refreshFeed(sort: SortOrder, category: Category?)
    suspend fun search(query: String, category: Category?, sort: SortOrder): List<Post>
    suspend fun getPost(id: String): Post?
    suspend fun getUserPosts(userId: String): List<Post>
    suspend fun getPostsByIds(ids: List<String>): List<Post>
    suspend fun registerView(id: String)
    suspend fun publish(newPost: NewPost): Post
    suspend fun getStats(userId: String): PostStats
}

/** Ordenação local, usada pelos dados falsos (no remoto quem ordena é o servidor). */
fun List<Post>.sortedByOrder(order: SortOrder): List<Post> = when (order) {
    SortOrder.POPULAR -> sortedByDescending { it.ratingAvg * 10 + it.views / 10.0 + it.interactions }
    SortOrder.RECENT -> sortedByDescending { it.createdAt }
    SortOrder.RATING -> sortedByDescending { it.ratingAvg }
    SortOrder.INTERACTIONS -> sortedByDescending { it.interactions }
}

class FakePostRepository(private val sessionManager: SessionManager) : PostRepository {

    private val feed = MutableStateFlow(FakeData.posts.sortedByOrder(SortOrder.RECENT))

    override fun observeFeed(): Flow<List<Post>> = feed.asStateFlow()

    override suspend fun refreshFeed(sort: SortOrder, category: Category?) {
        delay(400)
        val session = sessionManager.currentSession()
        var result = FakeData.posts.filter { category == null || it.category == category }
        if (session != null) {
            // Utilizador registado: primeiro o que é dos seus interesses ou de quem segue
            val me = FakeData.users.firstOrNull { it.id == session.userId }
            val follows = FakeData.followsByUser[session.userId].orEmpty()
            val (relevant, others) = result.partition { (me?.interests?.contains(it.category) == true) || it.authorId in follows }
            result = relevant.sortedByOrder(sort) + others.sortedByOrder(sort)
        } else {
            result = result.sortedByOrder(sort)
        }
        feed.value = result
    }

    override suspend fun search(query: String, category: Category?, sort: SortOrder): List<Post> {
        delay(200)
        return FakeData.posts
            .filter { category == null || it.category == category }
            .filter { query.isBlank() || it.title.contains(query, true) || it.description.contains(query, true) }
            .sortedByOrder(sort)
    }

    override suspend fun getPost(id: String): Post? = FakeData.posts.firstOrNull { it.id == id }

    override suspend fun getUserPosts(userId: String): List<Post> =
        FakeData.posts.filter { it.authorId == userId }.sortedByDescending { it.createdAt }

    override suspend fun registerView(id: String) {
        // Uma visualização por utilizador registado (igual ao posts-service)
        val userId = sessionManager.currentSession()?.userId ?: return
        if (!FakeData.views.getOrPut(id) { mutableSetOf() }.add(userId)) return
        val i = FakeData.posts.indexOfFirst { it.id == id }
        if (i >= 0) FakeData.posts[i] = FakeData.posts[i].copy(views = FakeData.posts[i].views + 1)
    }

    override suspend fun publish(newPost: NewPost): Post {
        delay(500)
        val session = sessionManager.currentSession() ?: error("É preciso login para publicar")
        val post = Post(
            id = FakeData.newId("p"),
            authorId = session.userId,
            authorUsername = session.username,
            title = newPost.title,
            description = newPost.description,
            category = newPost.category,
            type = newPost.type,
            photoUrl = newPost.localPhotoUri,
            latitude = newPost.latitude,
            longitude = newPost.longitude,
            locationName = newPost.locationName,
            distanceMeters = newPost.distanceMeters,
            durationSeconds = newPost.durationSeconds,
            difficulty = newPost.difficulty,
            createdAt = System.currentTimeMillis(),
        )
        FakeData.posts.add(0, post)
        feed.value = listOf(post) + feed.value
        return post
    }

    override suspend fun getStats(userId: String): PostStats {
        val mine = FakeData.posts.filter { it.authorId == userId }
        val histogram = MutableList(6) { 0 }
        mine.forEach { histogram[it.ratingAvg.toInt().coerceIn(0, 5)] += it.ratingCount }
        return PostStats(mine.size, mine.sumOf { it.views }, mine.sumOf { it.commentsCount }, mine.sumOf { it.likes }, histogram)
    }

    override suspend fun getPostsByIds(ids: List<String>): List<Post> {
        return ids.mapNotNull { id ->
            FakeData.posts.firstOrNull { it.id == id }
        }
    }

}

/** Implementação real: offline-first com Room (Lab 6). */
class RemotePostRepository(
    private val context: Context,
    private val postsApi: PostsApi,
    private val mediaApi: MediaApi,
    private val dao: PostDao,
) : PostRepository {

    override fun observeFeed(): Flow<List<Post>> = dao.observeFeed().map { list -> list.map { it.toDomain() } }

    override suspend fun refreshFeed(sort: SortOrder, category: Category?) {
        val fresh = postsApi.getFeed(sort.apiValue, category?.name).map { it.toDomain() }
        dao.replaceAll(fresh.mapIndexed { index, post -> post.toEntity(index) })
    }

    override suspend fun search(query: String, category: Category?, sort: SortOrder): List<Post> =
        postsApi.searchPosts(query.ifBlank { null }, category?.name, sort.apiValue).map { it.toDomain() }

    override suspend fun getPost(id: String): Post? =
        try {
            postsApi.getPost(id).toDomain()
        } catch (e: Exception) {
            dao.getById(id)?.toDomain() // sem rede: mostra a versão em cache
        }

    override suspend fun getUserPosts(userId: String): List<Post> = postsApi.getUserPosts(userId).map { it.toDomain() }

    override suspend fun registerView(id: String) { postsApi.registerView(id) }

    override suspend fun publish(newPost: NewPost): Post {
        // 1) Enviar a foto para o media-service (se houver)
        val photoUrl = newPost.localPhotoUri?.let { uploadPhoto(it) }
        // 2) Criar a publicação no posts-service
        val request = CreatePostRequest(
            title = newPost.title,
            description = newPost.description,
            category = newPost.category.name,
            type = newPost.type.name,
            photoUrl = photoUrl,
            latitude = newPost.latitude,
            longitude = newPost.longitude,
            locationName = newPost.locationName,
            distanceMeters = newPost.distanceMeters,
            durationSeconds = newPost.durationSeconds,
            difficulty = newPost.difficulty?.name,
        )
        return postsApi.createPost(request).toDomain()
    }

    private suspend fun uploadPhoto(localUri: String): String {
        val bytes = context.contentResolver.openInputStream(Uri.parse(localUri))?.use { it.readBytes() }
            ?: error("Não foi possível ler a foto")
        val body = bytes.toRequestBody("image/jpeg".toMediaType())
        val part = MultipartBody.Part.createFormData("file", "photo.jpg", body)
        return mediaApi.upload(part).url
    }

    override suspend fun getStats(userId: String): PostStats = postsApi.getStats(userId).toDomain()

    override suspend fun getPostsByIds(ids: List<String>): List<Post> {
        if (ids.isEmpty()) return emptyList()

        return postsApi.getPostsByIds(PostsByIdsRequest(postIds =  ids)).map { it.toDomain() }
    }
}
