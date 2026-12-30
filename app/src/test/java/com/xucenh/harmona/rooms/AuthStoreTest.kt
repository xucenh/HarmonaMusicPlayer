package com.xucenh.harmona.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthStoreTest {
    private val storage = FakeAuthStorage(
        initial = AuthSession("token-1", User(1L, "alice")),
    )

    @Test
    fun loadsStoredSessionAndSavesUpdates() {
        val store = AuthSessionStore(storage)
        assertEquals(AuthSession("token-1", User(1L, "alice")), store.session.value)

        store.save(AuthSession("token-2", User(2L, "bob")))
        assertEquals("token-2", storage.saved?.token)
        assertEquals("bob", store.session.value?.user?.username)

        store.updateUser(User(2L, "bobby"))
        assertEquals("bobby", store.session.value?.user?.username)
        assertEquals("bobby", storage.saved?.user?.username)
    }

    @Test
    fun clearIfTokenOnlyClearsMatchingToken() {
        val store = AuthSessionStore(storage)
        store.clearIfToken("other-token")
        assertEquals("token-1", store.session.value?.token)

        store.clearIfToken("token-1")
        assertNull(store.session.value)
        assertEquals(1, storage.clearCount)
    }

    @Test
    fun clearRemovesStoredSession() {
        val store = AuthSessionStore(storage)
        store.clear()
        assertNull(storage.saved)
        assertNull(store.session.value)
    }

    private class FakeAuthStorage(initial: AuthSession? = null) : AuthStorage {
        var saved: AuthSession? = initial
        var clearCount = 0

        override fun load(): AuthSession? = saved

        override fun save(session: AuthSession) {
            saved = session
        }

        override fun clear() {
            saved = null
            clearCount += 1
        }
    }
}
