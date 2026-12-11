package com.jhsoft.jha.task

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.File

/**
 * 失败记账:任务失败时在 [TaskService.recordTurn] 里记一行(目标 + 原因),下次组装提示词时把最近几条
 * 以「别重蹈覆辙」的清单形式带进去——agent 从自己的失败里学,而不是每次从零犯同一个错。
 * 只存本机一个 JSONL 文件,最多留 100 行;读不到就当没有,不挡任务。
 */
object FailureLog {
    private const val MAX_LINES = 100
    private const val MAX_GOAL = 120
    private const val MAX_REASON = 200

    fun file(context: Context): File = File(File(context.applicationContext.filesDir, "learn"), "failures.jsonl")

    suspend fun record(context: Context, goal: String, reason: String) = withContext(Dispatchers.IO) {
        runCatching {
            val f = file(context)
            f.parentFile?.mkdirs()
            val line = buildJsonObject {
                put("at", System.currentTimeMillis())
                put("goal", goal.trim().take(MAX_GOAL))
                put("reason", reason.trim().take(MAX_REASON))
            }.toString()
            val existing = if (f.isFile) f.readLines() else emptyList()
            val kept = (existing + line).takeLast(MAX_LINES)
            f.writeText(kept.joinToString("\n") + "\n")
        }
    }

    /** 最近几条失败的一行式清单(给提示词用);没有就空串。 */
    suspend fun recentHints(context: Context, limit: Int = 3): String = withContext(Dispatchers.IO) {
        val f = file(context)
        if (!f.isFile) return@withContext ""
        val lines = runCatching { f.readLines() }.getOrDefault(emptyList()).takeLast(limit)
        val hints = lines.mapNotNull { line ->
            val o = runCatching { Json.parseToJsonElement(line) as? JsonObject }.getOrNull() ?: return@mapNotNull null
            val goal = (o["goal"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val reason = (o["reason"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (goal.isEmpty() && reason.isEmpty()) null else "- goal: $goal — failed: $reason"
        }
        if (hints.isEmpty()) "" else "\n\nRecent failures on this phone. Avoid repeating the same mistake:\n" + hints.joinToString("\n")
    }
}
