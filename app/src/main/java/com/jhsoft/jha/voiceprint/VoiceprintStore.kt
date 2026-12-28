package com.jhsoft.jha.voiceprint

import android.content.Context
import android.content.SharedPreferences
import com.jhsoft.jha.core.workspace.AtomicFiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.math.sqrt

/** 灵敏度:余弦相似度门槛(越高越严)。CAM++ 同一人通常 >0.5,不同人多在 0.3 以下。 */
enum class VoiceprintSensitivity(val threshold: Float) {
    Chill(0.30f),
    Normal(0.40f),
    Strict(0.50f),
}

/** 一个已登记的声音(名字给人看,向量是它的声纹)。 */
data class VoiceprintProfile(val id: String, val name: String, val vector: FloatArray, val createdAt: Long) {
    override fun equals(other: Any?): Boolean =
        other is VoiceprintProfile && id == other.id && name == other.name &&
            createdAt == other.createdAt && vector.contentEquals(other.vector)

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + vector.contentHashCode()
        return result
    }
}

data class VoiceprintState(
    val enabled: Boolean = false,
    val sensitivity: VoiceprintSensitivity = VoiceprintSensitivity.Normal,
    val profiles: List<VoiceprintProfile> = emptyList(),
) {
    /** 真正拦不拦:开了且至少登记了一个声音。 */
    val enforced: Boolean get() = enabled && profiles.isNotEmpty()
}

/**
 * 声纹库:设置里逐个登记(名字 + 录音),验证时把来话算成向量跟每个登记比余弦,最高分过门槛才放行。
 * 存在本机一个 JSON 文件里(先写临时文件再改名),向量不外传。算向量经注入的 [embedder](真机是 sherpa)。
 */
class VoiceprintStore(
    private val file: File,
    private val embedder: (ShortArray) -> FloatArray,
    /** 模型下好了没:没下好时验证放行、登记返回 null(界面先引导下载),绝不把主人锁在外面。 */
    private val modelReady: () -> Boolean = { true },
) {
    private var current: VoiceprintState = read()
    private val _state = MutableStateFlow(current)
    val state: StateFlow<VoiceprintState> = _state.asStateFlow()

    @Synchronized fun snapshot(): VoiceprintState = current

    @Synchronized
    fun setEnabled(on: Boolean) = update { it.copy(enabled = on) }

    @Synchronized
    fun setSensitivity(sensitivity: VoiceprintSensitivity) = update { it.copy(sensitivity = sensitivity) }

    /** 几段登记录音(同一人读几句)求平均向量存成一个名字;模型没下好或向量为空(录音太短/全静音)返回 null。 */
    @Synchronized
    fun enroll(name: String, utterances: List<ShortArray>): VoiceprintProfile? {
        if (!modelReady()) return null
        val vectors = utterances.mapNotNull { pcm -> runCatching { embedder(pcm) }.getOrNull() }
            ?.filter { it.isNotEmpty() } ?: return null
        if (vectors.isEmpty()) return null
        val dim = vectors.minOf { it.size }
        val mean = FloatArray(dim)
        vectors.forEach { v -> for (i in 0 until dim) mean[i] += v[i] / vectors.size }
        val normalized = normalize(mean) ?: return null
        val profile = VoiceprintProfile(
            id = java.util.UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Voice" },
            vector = normalized,
            createdAt = System.currentTimeMillis(),
        )
        update { it.copy(profiles = it.profiles + profile) }
        return profile
    }

    @Synchronized
    fun remove(id: String) = update { it.copy(profiles = it.profiles.filter { p -> p.id != id }) }

    /** 这段话跟登记声音们的最高分和对应名字;没登记任何声音为 null。 */
    fun bestMatch(pcm: ShortArray): Pair<VoiceprintProfile, Float>? {
        val profiles = snapshot().profiles
        if (profiles.isEmpty()) return null
        val vector = runCatching { embedder(pcm) }.getOrNull() ?: return null
        return profiles.mapNotNull { p -> cosine(vector, p.vector)?.let { p to it } }
            .maxByOrNull { it.second }
    }

    /** 放行吗:没开/没登记不拦;开了就要求最高分过门槛(太短太静的音频上层自己先排除)。 */
    fun accept(pcm: ShortArray): Boolean {
        val state = snapshot()
        if (!state.enforced || !modelReady()) return true
        val best = bestMatch(pcm) ?: return false
        return best.second >= state.sensitivity.threshold
    }

    @Synchronized
    private fun update(block: (VoiceprintState) -> VoiceprintState) {
        current = block(current)
        _state.value = current
        save()
    }

    private fun save() {
        val o = buildJsonObject {
            put("enabled", current.enabled)
            put("sensitivity", current.sensitivity.name)
            put("profiles", buildJsonArray {
                current.profiles.forEach { p ->
                    add(buildJsonObject {
                        put("id", p.id)
                        put("name", p.name)
                        put("createdAt", p.createdAt)
                        put("vector", buildJsonArray { p.vector.forEach { add(JsonPrimitive(it)) } })
                    })
                }
            })
        }
        runCatching {
            file.parentFile?.mkdirs()
            AtomicFiles.write(file, o.toString(), durable = false, move = AtomicFiles.Move.Rename, fallback = AtomicFiles.Fallback.WriteDirect)
        }
    }

    private fun read(): VoiceprintState {
        val o = runCatching { Json.parseToJsonElement(file.readText()).jsonObject }.getOrNull() ?: return VoiceprintState()
        val profiles = (o["profiles"] as? JsonArray).orEmpty().mapNotNull { item ->
            val p = item as? JsonObject ?: return@mapNotNull null
            val id = (p["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val name = (p["name"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val vector = (p["vector"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.floatOrNull }
                ?.toFloatArray() ?: return@mapNotNull null
            if (vector.isEmpty()) return@mapNotNull null
            VoiceprintProfile(id, name, vector, (p["createdAt"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L)
        }
        return VoiceprintState(
            enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: false,
            sensitivity = (o["sensitivity"] as? JsonPrimitive)?.contentOrNull
                ?.let { runCatching { VoiceprintSensitivity.valueOf(it) }.getOrNull() } ?: VoiceprintSensitivity.Normal,
            profiles = profiles,
        )
    }

    companion object {
        fun cosine(a: FloatArray, b: FloatArray): Float? {
            val dim = minOf(a.size, b.size)
            if (dim == 0) return null
            var dot = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in 0 until dim) {
                dot += a[i].toDouble() * b[i].toDouble()
                normA += a[i].toDouble() * a[i]
                normB += b[i].toDouble() * b[i]
            }
            if (normA <= 0.0 || normB <= 0.0) return null
            return (dot / (sqrt(normA) * sqrt(normB))).toFloat()
        }

        fun normalize(vector: FloatArray): FloatArray? {
            var norm = 0.0
            vector.forEach { norm += it.toDouble() * it }
            if (norm <= 0.0) return null
            val scale = (1.0 / sqrt(norm)).toFloat()
            return FloatArray(vector.size) { vector[it] * scale }
        }

        @Volatile
        private var shared: VoiceprintStore? = null

        /** 全 App 共用的一份(模型走随包资源,见 [SpeakerEmbedder])。 */
        fun get(context: Context): VoiceprintStore = shared ?: synchronized(this) {
            shared ?: VoiceprintStore(
                File(context.applicationContext.filesDir, "voiceprint.json"),
                SpeakerEmbedder(context.applicationContext)::embed,
                modelReady = { SpeakerEmbedder.isInstalled(context.applicationContext) },
            ).also { shared = it }
        }
    }
}
