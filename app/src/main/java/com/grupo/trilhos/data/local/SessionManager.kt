package com.grupo.trilhos.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.grupo.trilhos.model.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.sessionStore by preferencesDataStore(name = "session")

/**
 * Guarda a sessão (token JWT + utilizador) com DataStore, para o login sobreviver a fechar a app.
 * Dono: Pessoa A.
 */
class SessionManager(private val context: Context, scope: CoroutineScope) {

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = stringPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val LAST_NOTIFICATION_CHECK = longPreferencesKey("last_notification_check")
    }

    /** Cópia em memória do token, para o interceptor do OkHttp a poder ler sem suspender. */
    @Volatile
    var currentToken: String? = null
        private set

    val session: Flow<Session?> = context.sessionStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        val userId = prefs[Keys.USER_ID]
        val username = prefs[Keys.USERNAME]
        if (token != null && userId != null && username != null) Session(userId, username, token) else null
    }

    init {
        scope.launch { session.collect { currentToken = it?.token } }
    }

    suspend fun currentSession(): Session? = session.first()

    suspend fun save(session: Session) {
        currentToken = session.token
        context.sessionStore.edit {
            it[Keys.TOKEN] = session.token
            it[Keys.USER_ID] = session.userId
            it[Keys.USERNAME] = session.username
        }
    }

    suspend fun clear() {
        currentToken = null
        context.sessionStore.edit {
            it.remove(Keys.TOKEN)
            it.remove(Keys.USER_ID)
            it.remove(Keys.USERNAME)
            it.remove(Keys.LAST_NOTIFICATION_CHECK)
        }
    }

    suspend fun lastNotificationCheck(): Long {
        val stored = context.sessionStore.data.first()[Keys.LAST_NOTIFICATION_CHECK]

        if (stored != null) return stored

        val initial = 0L
        setLastNotificationCheck(initial)
        return initial
    }

    suspend fun setLastNotificationCheck(time: Long) {
        context.sessionStore.edit { it[Keys.LAST_NOTIFICATION_CHECK] = time }
    }
}
