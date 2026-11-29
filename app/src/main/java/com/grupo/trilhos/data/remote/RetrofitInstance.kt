package com.grupo.trilhos.data.remote

import com.grupo.trilhos.BuildConfig
import com.grupo.trilhos.data.remote.api.InteractionsApi
import com.grupo.trilhos.data.remote.api.ListsApi
import com.grupo.trilhos.data.remote.api.MediaApi
import com.grupo.trilhos.data.remote.api.PostsApi
import com.grupo.trilhos.data.remote.api.SocialApi
import com.grupo.trilhos.data.remote.api.UsersApi
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Configuração do Retrofit (Lab 6). Um só cliente para todos os serviços, porque tudo passa pelo gateway.
 * [tokenProvider] devolve o JWT da sessão atual (ou null para visitantes).
 */
class RetrofitInstance(tokenProvider: () -> String?) {

    private val json = Json {
        ignoreUnknownKeys = true   // se o backend mandar campos a mais, não rebenta
        coerceInputValues = true
    }

    /** Acrescenta "Authorization: Bearer <token>" a todos os pedidos quando há login. */
    private val authInterceptor = Interceptor { chain ->
        val token = tokenProvider()
        val request = if (token != null) {
            chain.request().newBuilder().addHeader("Authorization", "Bearer $token").build()
        } else {
            chain.request()
        }
        chain.proceed(request)
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val usersApi: UsersApi = retrofit.create(UsersApi::class.java)
    val postsApi: PostsApi = retrofit.create(PostsApi::class.java)
    val mediaApi: MediaApi = retrofit.create(MediaApi::class.java)
    val interactionsApi: InteractionsApi = retrofit.create(InteractionsApi::class.java)
    val listsApi: ListsApi = retrofit.create(ListsApi::class.java)
    val socialApi: SocialApi = retrofit.create(SocialApi::class.java)
}
