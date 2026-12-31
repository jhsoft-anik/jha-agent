package com.jhsoft.jha.core.learn.memory

import com.jhsoft.jha.core.model.Author
import com.jhsoft.jha.core.model.ChatModel
import com.jhsoft.jha.core.model.Message
import com.jhsoft.jha.core.model.ModelJson
import com.jhsoft.jha.core.model.ModelJson.field
import com.jhsoft.jha.core.model.Part
import com.jhsoft.jha.core.model.Role
import com.jhsoft.jha.core.prompt.Prompts
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Suppress("EnumEntryName")
enum class NoteKind { added, updated, forgot, pending }

/**
 * 结果卡片下的一行。只带种类和编号,不带记忆内容:对话文件是明文,内容每次从加密的记忆里现取([text])。
 * [undoToken] 交给 [MemoryStore.undo];[pendingId] 是待批准的做法(「好」= approve,「不要」= 撤销或删除)。
 */
data class MemoryNote(val kind: NoteKind, val memoryId: String, val undoToken: String?, val pendingId: String?) {
    /** [item] 是 [memoryId] 此刻的那条;已经不在了(删掉、清空)时写「一条已删除的记忆」。 */
    fun text(item: MemoryItem?): String {
        val content = item?.content ?: DELETED
        return when (kind) {
            NoteKind.added -> "记住了:$content"
            NoteKind.updated -> "更新了:$content" + (item?.replaces?.let { "(原来:$it)" } ?: "")
            NoteKind.forgot -> if (item == null) "忘掉了一条记忆" else "忘掉了:$content"
            NoteKind.pending -> "要我以后都这样做吗?$content"
        }
    }

    companion object {
        const val DELETED = "一条已删除的记忆"
    }
}

/**
 * 任务结束后的一次单独调用(轻量模型,不带工具):只看用户本次说的话和相关的已有记忆,给出增改删。
 * 模型给的每一条都由代码再校验一遍;模型出错或回复不合格时什么也不做,不影响任务结局。
 */
class MemoryExtractor(private val model: ChatModel) {
    suspend fun extract(
        utterances: List<String>, related: List<MemoryItem>, store: MemoryStore,
        source: (String) -> MemorySource,
        graph: MemoryGraphStore? = null,
    ): List<Change> {
        if (utterances.none { it.isNotBlank() }) return emptyList()
        val labels = related.take(MAX_RELATED).mapIndexed { i, m -> "#${i + 1}" to m }.toMap()
        var rawText: String? = null
        val ops = try {
            ModelJson.completeParsed(
                model, PROMPT,
                listOf(Message(Role.User, listOf(Part.Text(request(utterances, labels))), Author.JHA)),
            ) { text ->
                rawText = text
                parse(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return emptyList()
        val said = UserUtterances().apply { utterances.forEach(::add) }
        val changes = ops.take(MAX_OPS).mapNotNull { apply(it, labels, said, store, source) }.toMutableList()
        if (graph != null) {
            val text = rawText
            if (text != null) {
                parseRelations(text).take(MAX_RELATIONS).forEach { rel ->
                    applyRelation(rel, utterances, graph, source)
                }
            }
        }
        return changes
    }

    private fun apply(o: JsonObject, labels: Map<String, MemoryItem>, said: UserUtterances, store: MemoryStore, source: (String) -> MemorySource): Change? {
        fun str(k: String) = (o[k] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
        val quote = str("quote")?.takeIf { said.contains(it) } ?: return null
        val keywords = (o["keywords"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: emptyList()
        val target = str("target")?.let { t -> labels[t] ?: labels["#$t"] }
        fun fromUser(content: String) = (listOf(content) + keywords).all { said.unsupportedSpecifics(it, quote).isEmpty() }
        return when (str("op")) {
            "add" -> {
                val kind = MemoryKind.entries.find { it.name == str("kind") } ?: return null
                val content = str("content")?.takeIf(::fromUser) ?: return null
                store.add(kind, content, keywords, source(quote)).getOrNull()
            }
            "update" -> {
                val t = target ?: return null
                // 一次性参数不能把长期偏好改掉
                if (ONE_OFF.containsMatchIn(quote)) return null
                val content = str("content")?.takeIf(::fromUser) ?: return null
                store.update(t.id, content, keywords.takeIf { it.isNotEmpty() }, source(quote)).getOrNull()
            }
            "forget" -> {
                val t = target ?: return null
                if (!FORGET.containsMatchIn(quote)) return null
                store.forget(t.id).getOrNull()
            }
            else -> null
        }
    }

    private fun applyRelation(
        rel: JsonObject, utterances: List<String>, graph: MemoryGraphStore,
        source: (String) -> MemorySource,
    ) {
        fun str(k: String) = (rel[k] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
        val subject = str("subject") ?: return
        val predicate = str("predicate") ?: return
        val target = str("target") ?: str("object") ?: return
        if (subject.isEmpty() || predicate.isEmpty() || target.isEmpty()) return
        val quote = str("quote")?.takeIf { q -> utterances.any { it.contains(q) } } ?: return
        // At least one end of the relation must be something the user actually said.
        val spoken = utterances.joinToString("\n").lowercase()
        if (subject.lowercase() !in spoken && target.lowercase() !in spoken) return
        graph.upsert(subject, predicate, target, source(quote)).getOrNull()
    }

    private fun request(utterances: List<String>, labels: Map<String, MemoryItem>) = buildString {
        appendLine("用户本次说的话:")
        utterances.filter { it.isNotBlank() }.forEachIndexed { i, u -> appendLine("${i + 1}. $u") }
        appendLine()
        if (labels.isEmpty()) append("已有的相关记忆:无")
        else {
            appendLine("已有的相关记忆:")
            labels.forEach { (label, m) -> appendLine("$label [${m.kind.name}] ${m.content}") }
        }
        appendLine()
        append(
            "另外在同一 JSON 对象里加 relations 数组(最多 ${MAX_RELATIONS} 条),只从用户原话里能直接读出的" +
                "人与人、人与地点/组织/事物的稳定关系中抽,例如 " +
                "{\"subject\":\"Rahim bhai\",\"predicate\":\"works at\",\"target\":\"City Bank\",\"quote\":\"原话片段\"};" +
                "没有合适的就给空数组。subject/predicate/target 用用户说话所用的语言,quote 一字不改地抄原话。"
        )
    }.trimEnd()

    companion object {
        const val MAX_OPS = 5
        const val MAX_RELATED = 10
        const val MAX_RELATIONS = 3
        private val FORGET = Regex("忘|别记|删|不用记|forget", RegexOption.IGNORE_CASE)
        private val ONE_OFF = Regex("这次|这一次|今天先|this time", RegexOption.IGNORE_CASE)

        val PROMPT: String by lazy { Prompts.role("memory_extract") }

        /** 与这次说的话相关的已有记忆(待批准的也给,免得重复提出同一条做法)。 */
        fun related(utterances: List<String>, items: List<MemoryItem>): List<MemoryItem> =
            MemoryIndex(items).search(utterances.joinToString("\n"), MAX_RELATED, includePending = true).map { it.first }

        /** 变更翻成结果卡片下的提示行。 */
        fun notes(changes: List<Change>): List<MemoryNote> = changes.map { c ->
            when (c) {
                is Change.Added ->
                    if (c.item.status == MemoryStatus.pending) MemoryNote(NoteKind.pending, c.item.id, c.undoToken, c.item.id)
                    else MemoryNote(NoteKind.added, c.item.id, c.undoToken, null)
                is Change.Updated ->
                    if (c.item.status == MemoryStatus.pending) MemoryNote(NoteKind.pending, c.item.id, c.undoToken, c.item.id)
                    else MemoryNote(NoteKind.updated, c.item.id, c.undoToken, null)
                is Change.Forgot -> MemoryNote(NoteKind.forgot, c.before.id, c.undoToken, null)
            }
        }

        /** 回复里第一个能读的 JSON 对象(见 [ModelJson]);不合格返回 null。 */
        internal fun parse(text: String): List<JsonObject>? {
            val obj = ModelJson.firstObject(text) ?: return null
            return (obj.field("ops", "operations") as? JsonArray)?.mapNotNull { it as? JsonObject }
        }

        /** Same reply object's `relations` array, if present. */
        internal fun parseRelations(text: String): List<JsonObject> {
            val obj = ModelJson.firstObject(text) ?: return emptyList()
            return (obj.field("relations") as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
        }
    }
}
