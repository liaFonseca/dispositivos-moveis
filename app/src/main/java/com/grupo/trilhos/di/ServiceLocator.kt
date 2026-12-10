package com.grupo.trilhos.di

import android.app.Application
import android.content.Context
import com.grupo.trilhos.BuildConfig
import com.grupo.trilhos.data.local.AppDatabase
import com.grupo.trilhos.data.local.PendingPostQueue
import com.grupo.trilhos.data.local.SessionManager
import com.grupo.trilhos.data.remote.RetrofitInstance
import com.grupo.trilhos.data.repository.AuthRepository
import com.grupo.trilhos.data.repository.FakeAuthRepository
import com.grupo.trilhos.data.repository.FakeInteractionRepository
import com.grupo.trilhos.data.repository.FakeListRepository
import com.grupo.trilhos.data.repository.FakePostRepository
import com.grupo.trilhos.data.repository.FakeSocialRepository
import com.grupo.trilhos.data.repository.FakeUserRepository
import com.grupo.trilhos.data.repository.InteractionRepository
import com.grupo.trilhos.data.repository.ListRepository
import com.grupo.trilhos.data.repository.PostRepository
import com.grupo.trilhos.data.repository.RemoteAuthRepository
import com.grupo.trilhos.data.repository.RemoteInteractionRepository
import com.grupo.trilhos.data.repository.RemoteListRepository
import com.grupo.trilhos.data.repository.RemotePostRepository
import com.grupo.trilhos.data.repository.RemoteSocialRepository
import com.grupo.trilhos.data.repository.RemoteUserRepository
import com.grupo.trilhos.data.repository.SocialRepository
import com.grupo.trilhos.data.repository.UserRepository
import com.grupo.trilhos.util.ConnectivityObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Sítio único onde se criam os repositórios (o equivalente ao TaskRepositoryProvider dos labs).
 * Os ViewModels e os Workers vão buscar os repositórios aqui.
 *
 * USE_FAKE_DATA (app/build.gradle.kts) escolhe entre dados falsos e o backend real.
 * Dica: se só um serviço estiver pronto, podem trocar só essa linha (ex.: postRepository real, resto falso).
 */
object ServiceLocator {

    private lateinit var appContext: Context
    private val useFake = BuildConfig.USE_FAKE_DATA

    /** Scope que vive enquanto a app vive (para coisas que não pertencem a um ecrã). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val sessionManager by lazy { SessionManager(appContext, applicationScope) }

    private val database by lazy { AppDatabase.getInstance(appContext) }

    /** Estado da rede, partilhado pelos ecrãs que se adaptam à falta de Internet (feed, publicar). */
    val connectivityObserver by lazy { ConnectivityObserver(appContext) }

    /** Publicações feitas offline, enviadas pelo PublishWorker quando houver rede (Pessoa B). */
    val pendingPostQueue by lazy { PendingPostQueue(appContext, database.pendingPostDao()) }

    private val retrofit by lazy { RetrofitInstance(tokenProvider = { sessionManager.currentToken }) }

    // ---------- Pessoa A ----------
    val authRepository: AuthRepository by lazy {
        if (useFake) FakeAuthRepository(sessionManager) else RemoteAuthRepository(retrofit.usersApi, sessionManager)
    }

    val userRepository: UserRepository by lazy {
        if (useFake) FakeUserRepository(sessionManager) else RemoteUserRepository(retrofit.usersApi)
    }

    // ---------- Pessoa B ----------
    val postRepository: PostRepository by lazy {
        if (useFake) FakePostRepository(sessionManager)
        else RemotePostRepository(appContext, retrofit.postsApi, retrofit.mediaApi, database.postDao())
    }

    // ---------- Pessoa C ----------
    val interactionRepository: InteractionRepository by lazy {
        if (useFake) FakeInteractionRepository(sessionManager) else RemoteInteractionRepository(retrofit.interactionsApi)
    }

    val listRepository: ListRepository by lazy {
        if (useFake) FakeListRepository() else RemoteListRepository(retrofit.listsApi)
    }

    val socialRepository: SocialRepository by lazy {
        if (useFake) FakeSocialRepository(sessionManager) else RemoteSocialRepository(retrofit.socialApi)
    }

    fun getApplication(): Application = appContext as Application
}
