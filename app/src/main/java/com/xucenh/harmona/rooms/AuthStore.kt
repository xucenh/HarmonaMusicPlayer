package com.xucenh.harmona.rooms

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface AuthStorage {
    fun load(): AuthSession?
    fun save(session: AuthSession)
    fun clear()
}

class SharedPreferencesAuthStorage(context: Context) : AuthStorage {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): AuthSession? {
        val token = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotEmpty() } ?: return null
        val username = prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotEmpty() } ?: return null
        val userId = prefs.getLong(KEY_USER_ID, Long.MIN_VALUE)
        if (userId == Long.MIN_VALUE) return null
        return AuthSession(token = token, user = User(userId, username))
    }

    override fun save(session: AuthSession) {
        prefs.edit()
            .putString(KEY_TOKEN, session.token)
            .putLong(KEY_USER_ID, session.user.id)
            .putString(KEY_USERNAME, session.user.username)
            .apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER_ID).remove(KEY_USERNAME).apply()
    }

    private companion object {
        const val PREFS_NAME = "harmona_auth"
        const val KEY_TOKEN = "token"
        const val KEY_USER_ID = "user_id"
        const val KEY_USERNAME = "username"
    }
}

class AuthSessionStore(private val storage: AuthStorage) {
    private val _session = MutableStateFlow(storage.load())
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    @Synchronized
    fun save(session: AuthSession) {
        storage.save(session)
        _session.value = session
    }

    @Synchronized
    fun updateUser(user: User) {
        val current = _session.value ?: return
        if (current.user == user) return
        val updated = current.copy(user = user)
        storage.save(updated)
        _session.value = updated
    }

    @Synchronized
    fun clear() {
        storage.clear()
        _session.value = null
    }

    @Synchronized
    fun clearIfToken(token: String) {
        if (_session.value?.token == token) {
            clear()
        }
    }
}
