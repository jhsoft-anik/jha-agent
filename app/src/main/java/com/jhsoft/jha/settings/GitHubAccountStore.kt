package com.jhsoft.jha.settings

import android.content.Context
import com.jhsoft.jha.core.net.NetProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Base64
import java.util.concurrent.TimeUnit

/** 连上的 GitHub 账号(只留登录名和显示名给界面看;令牌本身不进这个状态)。 */
data class GitHubAccountState(val login: String? = null, val name: String? = null) {
    val connected: Boolean get() = login != null
}

data class GitHubUser(val login: String, val name: String?)

/** 连 GitHub 时的失败种类,界面据此换成对应的人话。 */
enum class GitHubVerifyError { BadToken, Network, Unexpected }

class GitHubVerifyException(val kind: GitHubVerifyError) : Exception(kind.name)

/**
 * GitHub 账号连接:用户贴一个 Personal Access Token(state 里不存明文 — 经 [KeyCipher] 加密后存本机偏好),
 * 用 `GET /user` 当场验过才算连上。连上后后台任务的沙箱 shell 里带 `GH_TOKEN`/`GITHUB_TOKEN`,
 * git/curl/GitHub API 都能直接用(见 MikaApp.workspaceEnv);断开即清。
 */
class GitHubAccountStore(
    private val prefs: android.content.SharedPreferences,
    private val cipher: KeyCipher,
    private val client: OkHttpClient = defaultClient(),
) {
    private val _state = MutableStateFlow(
        GitHubAccountState(
            login = prefs.getString(KEY_LOGIN, null),
            name = prefs.getString(KEY_NAME, null),
        ).takeIf { prefs.getString(KEY_TOKEN, null) != null } ?: GitHubAccountState(),
    )
    val state: StateFlow<GitHubAccountState> = _state.asStateFlow()

    /** 存着的令牌(解密后);没连或解不开(换机/密钥失效)为 null。只给沙箱环境用,不给界面显示。 */
    @Synchronized
    fun token(): String? {
        val encoded = prefs.getString(KEY_TOKEN, null) ?: return null
        return runCatching {
            String(cipher.decrypt(Base64.getDecoder().decode(encoded)), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** 验过的令牌和账号一起存下,界面立刻变「已连接」。 */
    @Synchronized
    fun save(token: String, user: GitHubUser) {
        val encrypted = Base64.getEncoder().encodeToString(cipher.encrypt(token.toByteArray(Charsets.UTF_8)))
        prefs.edit()
            .putString(KEY_TOKEN, encrypted)
            .putString(KEY_LOGIN, user.login)
            .putString(KEY_NAME, user.name)
            .apply()
        _state.value = GitHubAccountState(user.login, user.name)
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_LOGIN).remove(KEY_NAME).apply()
        _state.value = GitHubAccountState()
    }

    /** 拿令牌问一次 GitHub 本人是谁;问通了(或问出确切的账号信息)才回 [GitHubUser]。 */
    suspend fun verify(token: String): GitHubUser = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/user")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "JHA")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: Exception) {
            throw GitHubVerifyException(GitHubVerifyError.Network)
        }
        response.use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401) throw GitHubVerifyException(GitHubVerifyError.BadToken)
            if (resp.code == 403 && body.contains("rate limit")) throw GitHubVerifyException(GitHubVerifyError.Network)
            if (resp.code == 403) throw GitHubVerifyException(GitHubVerifyError.BadToken)
            if (!resp.isSuccessful) throw GitHubVerifyException(GitHubVerifyError.Unexpected)
            parseUser(body) ?: throw GitHubVerifyException(GitHubVerifyError.Unexpected)
        }
    }

    companion object {
        private const val KEY_TOKEN = "tokenEnc"
        private const val KEY_LOGIN = "login"
        private const val KEY_NAME = "name"

        /** `GET /user` 的返回里取登录名和显示名;读不懂为 null。 */
        fun parseUser(body: String): GitHubUser? = runCatching {
            val o = Json.parseToJsonElement(body) as? JsonObject ?: return null
            val login = (o["login"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            GitHubUser(login, (o["name"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() })
        }.getOrNull()

        fun defaultClient(): OkHttpClient = NetProxy.shared.client(OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS))

        @Volatile
        private var shared: GitHubAccountStore? = null

        /** 全 App 共用的一份(加密走 Android Keystore)。 */
        fun get(context: Context): GitHubAccountStore = shared ?: synchronized(this) {
            shared ?: GitHubAccountStore(
                context.applicationContext.getSharedPreferences("github-account", Context.MODE_PRIVATE),
                KeystoreKeyCipher("jha-github-token"),
            ).also { shared = it }
        }
    }
}
