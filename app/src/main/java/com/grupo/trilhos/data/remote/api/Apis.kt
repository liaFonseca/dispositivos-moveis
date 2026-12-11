package com.grupo.trilhos.data.remote.api

import com.grupo.trilhos.data.remote.dto.AddToListRequest
import com.grupo.trilhos.data.remote.dto.AuthResponse
import com.grupo.trilhos.data.remote.dto.CommentDto
import com.grupo.trilhos.data.remote.dto.CommentRequest
import com.grupo.trilhos.data.remote.dto.CreateListRequest
import com.grupo.trilhos.data.remote.dto.CreatePostRequest
import com.grupo.trilhos.data.remote.dto.FavoriteListDto
import com.grupo.trilhos.data.remote.dto.LoginRequest
import com.grupo.trilhos.data.remote.dto.MediaDto
import com.grupo.trilhos.data.remote.dto.MessageDto
import com.grupo.trilhos.data.remote.dto.MyInteractionDto
import com.grupo.trilhos.data.remote.dto.NotificationDto
import com.grupo.trilhos.data.remote.dto.PostDto
import com.grupo.trilhos.data.remote.dto.PostsByIdsRequest
import com.grupo.trilhos.data.remote.dto.RatingRequest
import com.grupo.trilhos.data.remote.dto.RegisterRequest
import com.grupo.trilhos.data.remote.dto.SendMessageRequest
import com.grupo.trilhos.data.remote.dto.StatsDto
import com.grupo.trilhos.data.remote.dto.UpdateProfileRequest
import com.grupo.trilhos.data.remote.dto.UserDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/*
 * Uma interface Retrofit por micro-serviço (Lab 6).
 * Todas passam pelo API Gateway; o prefixo do caminho diz ao nginx para que serviço vai o pedido:
 *   /auth, /users  -> users-service        (Pessoa A)
 *   /posts         -> posts-service        (Pessoa B)
 *   /media         -> media-service        (Pessoa B)
 *   /interactions  -> interactions-service (Pessoa C)
 *   /lists         -> lists-service        (Pessoa C)
 *   /social        -> social-service       (Pessoa C)
 * Este ficheiro é o "contrato da API" do lado da app: se mudarem um endpoint no backend, mudem aqui também.
 */

interface UsersApi {
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @GET("users/me")
    suspend fun me(): UserDto

    @GET("users/me/following")
    suspend fun getFollowingUsers(): List<UserDto>

    @PUT("users/me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): UserDto

    @GET("users/{id}")
    suspend fun getUser(@Path("id") id: String): UserDto

    @GET("users")
    suspend fun searchUsers(@Query("q") query: String): List<UserDto>

    @POST("users/{id}/follow")
    suspend fun follow(@Path("id") id: String): Response<Unit>

    @DELETE("users/{id}/follow")
    suspend fun unfollow(@Path("id") id: String): Response<Unit>
}

interface PostsApi {
    /** Feed: visitante = por popularidade; com token = por interesses/quem segue (o servidor decide). */
    @GET("posts/feed")
    suspend fun getFeed(
        @Query("sort") sort: String,
        @Query("category") category: String? = null,
    ): List<PostDto>

    @GET("posts")
    suspend fun searchPosts(
        @Query("q") query: String? = null,
        @Query("category") category: String? = null,
        @Query("sort") sort: String? = null,
    ): List<PostDto>

    @GET("posts/{id}")
    suspend fun getPost(@Path("id") id: String): PostDto

    @POST("posts")
    suspend fun createPost(@Body body: CreatePostRequest): PostDto

    @POST("posts/by-ids")
    suspend fun getPostsByIds(@Body body: PostsByIdsRequest): List<PostDto>

    @POST("posts/{id}/view")
    suspend fun registerView(@Path("id") id: String): Response<Unit>

    @GET("posts/by-user/{userId}")
    suspend fun getUserPosts(@Path("userId") userId: String): List<PostDto>

    @GET("posts/stats/{userId}")
    suspend fun getStats(@Path("userId") userId: String): StatsDto
}

interface MediaApi {
    @Multipart
    @POST("media")
    suspend fun upload(@Part file: MultipartBody.Part): MediaDto
}

interface InteractionsApi {
    @GET("interactions/posts/{postId}/comments")
    suspend fun getComments(@Path("postId") postId: String): List<CommentDto>

    @POST("interactions/posts/{postId}/comments")
    suspend fun addComment(@Path("postId") postId: String, @Body body: CommentRequest): CommentDto

    /** Se já dei gosto e quantas estrelas dei (precisa de login). */
    @GET("interactions/posts/{postId}/me")
    suspend fun getMyInteraction(@Path("postId") postId: String): MyInteractionDto

    @PUT("interactions/posts/{postId}/rating")
    suspend fun rate(@Path("postId") postId: String, @Body body: RatingRequest): Response<Unit>

    @POST("interactions/posts/{postId}/like")
    suspend fun like(@Path("postId") postId: String): Response<Unit>

    @DELETE("interactions/posts/{postId}/like")
    suspend fun unlike(@Path("postId") postId: String): Response<Unit>
}

interface ListsApi {
    @GET("lists")
    suspend fun getMyLists(): List<FavoriteListDto>

    @POST("lists")
    suspend fun createList(@Body body: CreateListRequest): FavoriteListDto

    @POST("lists/{listId}/posts")
    suspend fun addToList(@Path("listId") listId: String, @Body body: AddToListRequest): FavoriteListDto

    @DELETE("lists/{listId}/posts/{postId}")
    suspend fun removeFromList(@Path("listId") listId: String, @Path("postId") postId: String): FavoriteListDto

    @DELETE("lists/{list_id}")
    suspend fun deleteList(@Path("list_id") listId: String)
}

interface SocialApi {

    @GET("social/messages")
    suspend fun getMessages(
        @Query("other_user_id") otherUserId: String? = null,
        @Query("limit") limit: Int = 100,
        @Query("before_created_at") beforeCreatedAt: Long? = null,
        @Query("before_id") beforeId: String? = null,
        @Query("after_created_at") afterCreatedAt: Long? = null,
        @Query("after_id") afterId: String? = null
    ): List<MessageDto>

    @POST("social/messages")
    suspend fun sendMessage(@Body body: SendMessageRequest): MessageDto

    /** Notificações mais recentes do que [since] (epoch millis). Usado pelo NotificationWorker. */
    @GET("social/notifications")
    suspend fun getNotifications(@Query("since") since: Long): List<NotificationDto>
}
