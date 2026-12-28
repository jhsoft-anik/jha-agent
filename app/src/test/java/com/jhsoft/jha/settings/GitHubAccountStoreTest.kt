package com.jhsoft.jha.settings

import com.jhsoft.jha.settings.FeatureFlagsCapsuleTest.MemoryPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class GitHubAccountStoreTest {

    private fun store(prefs: MemoryPrefs) = GitHubAccountStore(
        prefs,
        AesGcmKeyCipher { SecretKeySpec(ByteArray(32) { 7 }, "AES") },
    )

    @Test
    fun tokenIsStoredEncryptedAndRestoresAccount() {
        val prefs = MemoryPrefs()
        val store = store(prefs)
        assertFalse(store.state.value.connected)
        assertNull(store.token())

        store.save("ghp_secret-token", GitHubUser("junior-dev", "Junior Dev"))
        assertEquals("junior-dev", store.state.value.login)
        assertEquals("Junior Dev", store.state.value.name)
        assertEquals("ghp_secret-token", store(prefs).token())
        assertEquals("junior-dev", store(prefs).state.value.login)

        val stored = prefs.getString("tokenEnc", null)!!
        assertFalse("ciphertext must not contain the plain token", stored.contains("ghp_secret"))
    }

    @Test
    fun clearDropsTokenAndAccount() {
        val prefs = MemoryPrefs()
        val store = store(prefs)
        store.save("github_pat_x", GitHubUser("octo", null))
        store.clear()
        assertFalse(store.state.value.connected)
        assertNull(store(prefs).token())
        assertNull(store(prefs).state.value.login)
    }

    @Test
    fun parseUserReadsLoginAndName() {
        assertEquals(GitHubUser("octocat", "The Octocat"), GitHubAccountStore.parseUser("""{"login":"octocat","name":"The Octocat"}"""))
        assertEquals(GitHubUser("octocat", null), GitHubAccountStore.parseUser("""{"login":"octocat","name":null}"""))
        assertNull(GitHubAccountStore.parseUser("""{"name":"No Login"}"""))
        assertNull(GitHubAccountStore.parseUser("not json"))
    }
}
