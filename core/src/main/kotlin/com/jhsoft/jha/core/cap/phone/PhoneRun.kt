package com.jhsoft.jha.core.cap.phone

import com.jhsoft.jha.core.model.Part
import com.jhsoft.jha.core.prompt.Prompts
import com.jhsoft.jha.core.run.SKIPPED_FOR_NEW_MESSAGE
import com.jhsoft.jha.core.run.waitOrSteer
import com.jhsoft.jha.core.tool.failCode
import com.jhsoft.jha.core.tool.ArgError
import com.jhsoft.jha.core.tool.Args
import com.jhsoft.jha.core.tool.Risk
import com.jhsoft.jha.core.tool.SubActions
import com.jhsoft.jha.core.tool.ToolContext
import com.jhsoft.jha.core.tool.ToolDef
import com.jhsoft.jha.core.tool.ToolExecution
import com.jhsoft.jha.core.tool.Verb
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import com.jhsoft.jha.core.screen.uistate.screen
import com.jhsoft.jha.core.screen.uistate.session

/** 根据每一步读到的当前无障碍树重新定位目标,然后把动作交回统一执行入口。 */
internal object PhoneRun : PhoneTool {
    override val verb = Verb.PhoneRun
    override val risk = Risk.Write
    override val composite = true
    override val label = "连续操作手机"
    override val def = ToolDef("phone_run", Prompts.tool("phone_run"), mapOf(
        "commands" to buildJsonObject {
            put("type", "array"); put("minItems", 1); put("maxItems", 30)
            put("description", "Ordered commands. Each target is found again on the current screen before acting.")
            put("items", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("op", buildJsonObject { put("type", "string"); put("enum", JsonArray(listOf("launch", "tap", "type", "clear", "scroll", "swipe", "key", "back", "wait", "assert", "observe").map(::JsonPrimitive))) })
                    for (key in listOf("targetText", "resourceId", "role", "text", "packageName", "direction", "whenText", "key"))
                        put(key, buildJsonObject { put("type", "string") })
                    for (key in listOf("x", "y", "amount", "timeoutMs", "startX", "startY", "endX", "endY", "durationMs"))
                        put(key, buildJsonObject { put("type", "integer") })
                    put("present", buildJsonObject { put("type", "boolean") })
                    put("pressEnter", buildJsonObject { put("type", "boolean") })
                    put("cold", buildJsonObject { put("type", "boolean") })
                })
                put("required", JsonArray(listOf(JsonPrimitive("op"))))
                put("additionalProperties", false)
            })
        },
    ), listOf("commands"))

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution = ctx.session.textOnly { runCommands(a, ctx) }

    private suspend fun runCommands(a: Args, ctx: ToolContext): ToolExecution {
        val commands = a.o["commands"] as? JsonArray ?: throw ArgError("commands", "must be an array")
        if (commands.size !in 1..30) throw ArgError("commands", "must have 1-30 items")
        val sub = ctx.sub ?: return failed("actions_unavailable")
        val steps = mutableListOf<JsonObject>()
        var stop: String? = null
        var finalScreen: JsonObject? = null
        // 最后一步是不是已经把当前屏带回来了(带回来就不用结尾再读一屏)
        var endedOnScreen = false
        for ((index, raw) in commands.withIndex()) {
            val command = raw as? JsonObject ?: throw ArgError("commands[$index]", "must be an object")
            val op = command.string("op") ?: throw ArgError("commands[$index].op", "required")
            if (op !in setOf("launch", "tap", "type", "clear", "scroll", "swipe", "key", "back", "wait", "assert", "observe"))
                throw ArgError("commands[$index].op", "unknown operation")
            val whenText = command.string("whenText")
            if (whenText != null && !hasText(ctx, whenText)) {
                stop = "condition_unmet"
                steps += row(index, op, false, stop, executed = false)
                break
            }
            val result = when (op) {
                "launch" -> {
                    val pkg = command.string("packageName") ?: throw ArgError("commands[$index].packageName", "required")
                    run(sub, ctx, index, "phone_launch_app", buildJsonObject { put("package", pkg); if (command.boolean("cold") == true) put("cold", true) })
                }
                "tap", "type", "clear" -> {
                    val target = select(sub, ctx, index, command, op != "tap")
                    if (target.error != null) {
                        stop = target.error
                        steps += row(index, op, false, stop, executed = false)
                        break
                    }
                    val args = if (op == "tap") buildJsonObject {
                        target.ref?.let { put("ref", it); put("snapshotId", target.snapshotId!!) }
                        if (target.ref == null) {
                            put("x", target.x ?: command.integer("x")!!); put("y", target.y ?: command.integer("y")!!)
                            command.string("targetText")?.let { put("target", it) }
                        }
                    } else buildJsonObject {
                        if (op == "type") {
                            put("text", command.string("text") ?: throw ArgError("commands[$index].text", "required"))
                            if (command.boolean("pressEnter") == true) put("pressEnter", true)
                        }
                        target.ref?.let { put("ref", it); put("snapshotId", target.snapshotId!!) }
                    }
                    run(sub, ctx, index, when (op) { "tap" -> "phone_tap"; "type" -> "phone_type_text"; else -> "phone_clear_text" }, args)
                }
                "scroll" -> {
                    val dir = command.string("direction") ?: throw ArgError("commands[$index].direction", "required")
                    if (dir !in setOf("up", "down", "left", "right")) throw ArgError("commands[$index].direction", "invalid")
                    val amount = command.integer("amount") ?: 3
                    if (amount !in 1..20) throw ArgError("commands[$index].amount", "must be 1-20")
                    run(sub, ctx, index, "phone_scroll", buildJsonObject { put("direction", dir); put("amount", amount) })
                }
                "back" -> run(sub, ctx, index, "phone_back", JsonObject(emptyMap()))
                "key" -> {
                    val key = command.string("key") ?: throw ArgError("commands[$index].key", "required")
                    run(sub, ctx, index, "phone_press_key", buildJsonObject { put("key", key) })
                }
                "swipe" -> {
                    val coordinates = listOf("startX", "startY", "endX", "endY")
                    if (coordinates.any { command.integer(it) !in 0..999 }) throw ArgError("commands[$index]", "swipe coordinates must be 0-999")
                    run(sub, ctx, index, "phone_swipe", buildJsonObject {
                        coordinates.forEach { put(it, command.integer(it)!!) }
                        command.integer("durationMs")?.let { put("durationMs", it) }
                    })
                }
                "wait", "assert" -> {
                    val text = command.string("targetText") ?: throw ArgError("commands[$index].targetText", "required")
                    val present = command.boolean("present") ?: true
                    val timeout = if (op == "assert") 0 else command.integer("timeoutMs") ?: 5_000
                    if (timeout !in 0..10_000) throw ArgError("commands[$index].timeoutMs", "must be 0-10000")
                    // 等的时候用户插了话:不再等,这一条和后面的都不做,先读那句话
                    val found = awaitText(ctx, text, present, timeout)
                    if (found == null) failCode(SKIPPED_FOR_NEW_MESSAGE)
                    else ToolExecution(buildJsonObject { put("ok", found); if (!found) put("error", "condition_unmet") })
                }
                else -> run(sub, ctx, index, "phone_list_elements", JsonObject(emptyMap()))
            }
            val content = result.content
            val ok = content["ok"] == JsonPrimitive(true)
            val error = (content["error"] as? JsonPrimitive)?.contentOrNull
            steps += row(index, op, ok, error, content["executed"] != JsonPrimitive(false))
            (content["screen"] as? JsonObject)?.let { finalScreen = it }
            if (op == "observe") finalScreen = content
            if (!ok) { stop = error ?: "failed"; break }
            if (content["app_switched"] != null) { stop = "app_switched"; break }
            if (content["opened"] != null) { stop = "opened_elsewhere"; break }
            val screen = content["screen"] as? JsonObject
            if (content["captureError"] != null || screen?.get("captureError") != null) { stop = "display_capture_unavailable"; break }
            if (screen?.get("imageReason") != null) { stop = "screen_needs_review"; break }
            endedOnScreen = screen != null || op == "observe"
        }
        // 最后一步已经带回当前屏就不再白读一屏;停下或最后一步没带屏时照旧读一次,让模型看到停下的页面
        if (stop != null || !endedOnScreen) {
            val last = run(sub, ctx, commands.size, "phone_list_elements", JsonObject(emptyMap()))
            if (last.content["ok"] == JsonPrimitive(true)) finalScreen = last.content
            else if (stop == null) stop = "final_read_failed"
        }
        return ToolExecution(buildJsonObject {
            put("ok", stop == null)
            stop?.let { put("error", "phone_run_stopped"); put("reason", it); put("recoverable", true) }
            put("completed", steps.count { it["ok"] == JsonPrimitive(true) })
            put("total", commands.size)
            put("steps", JsonArray(steps))
            finalScreen?.let { put("screen", it) }
        })
    }

    private data class Target(val ref: String? = null, val snapshotId: String? = null, val error: String? = null, val x: Int? = null, val y: Int? = null)

    private suspend fun select(sub: SubActions, ctx: ToolContext, index: Int, command: JsonObject, editable: Boolean): Target {
        // 复合工具(do_each 的 @item)直接给 ref + snapshotId:跳过按字重找,原样点。
        val directRef = command.string("ref")
        val directSid = command.string("snapshotId")
        if (directRef != null && directSid != null) return Target(ref = directRef, snapshotId = directSid)
        val text = command.string("targetText")
        val id = command.string("resourceId")
        val role = command.string("role")
        if (text == null && id == null && role == null) {
            if (editable) return Target()
            val x = command.integer("x"); val y = command.integer("y")
            return if (x in 0..999 && y in 0..999) Target() else Target(error = "target_required")
        }
        val query = run(sub, ctx, index, "phone_query", buildJsonObject {
            text?.let { put("text", it) }; id?.let { put("resourceId", it) }; role?.let { put("role", it) }; put("limit", 100)
        })
        if (query.content["ok"] != JsonPrimitive(true)) return Target(error = "query_failed")
        if (query.content["truncated"] == JsonPrimitive(true)) return Target(error = "ambiguous_target")
        val sid = (query.content["snapshotId"] as? JsonPrimitive)?.contentOrNull ?: return Target(error = "no_snapshot")
        val refKey = if (editable) "editRef" else "actionRef"
        val matched = (query.content["matches"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            .filter { it["enabled"] != JsonPrimitive(false) }
        // 查询是「包含」匹配:找 .../id/send 会带出 .../id/send_emoticon_button(WhatsApp 输入栏的表情按钮),
        // 不收窄的话不是点错就是 ambiguous_target。有人把整串 ID 给全了,就只认整串对上的。
        val byId = id?.let { wanted -> matched.filter { (it["resourceId"] as? JsonPrimitive)?.contentOrNull?.equals(wanted, true) == true } }.orEmpty()
        val pool = byId.takeIf { it.isNotEmpty() } ?: matched
        val all = pool.filter { (it[refKey] ?: it["ref"]) is JsonPrimitive }
        val exact = text?.let { t -> all.filter { (it["name"] as? JsonPrimitive)?.contentOrNull?.equals(t, true) == true } }.orEmpty()
        val candidates = (exact.takeIf { it.isNotEmpty() } ?: all).let { items ->
            val preferred = items.filter { it[if (editable) "editable" else "clickable"] == JsonPrimitive(true) }
            preferred.takeIf { it.isNotEmpty() } ?: items
        }
        if (candidates.isEmpty()) {
            // 找到目标但它(和祖先)都不给点按动作:按它在屏上的位置点坐标,别直接报 target_not_found。
            // 只对点按这么做;打字没有坐标这回事,仍按没找到报。
            if (!editable && pool.size == 1) {
                val center = coordinateCenter(pool.single())
                if (center != null) return Target(x = center.first, y = center.second)
            }
            return Target(error = "target_not_found")
        }
        if (candidates.size != 1) return Target(error = "ambiguous_target")
        return Target(((candidates.single()[refKey] ?: candidates.single()["ref"]) as JsonPrimitive).content, sid)
    }

    /** 匹配项在屏上的中心坐标(0-999);bounds 不是四个 0-999 的数就为 null。 */
    private fun coordinateCenter(match: JsonObject): Pair<Int, Int>? {
        val bounds = (match["bounds"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull } ?: return null
        if (bounds.size != 4 || bounds.any { it !in 0..999 } || bounds[2] <= bounds[0] || bounds[3] <= bounds[1]) return null
        return (bounds[0] + bounds[2]) / 2 to (bounds[1] + bounds[3]) / 2
    }

    private suspend fun run(sub: SubActions, ctx: ToolContext, index: Int, name: String, args: JsonObject): ToolExecution =
        sub.run(Part.ToolCall("${ctx.callId}.${index + 1}.$name", name, args.toString()))

    /** 等到文字出现(或消失);用户插话撤掉了这次等待时为 null。 */
    private suspend fun awaitText(ctx: ToolContext, text: String, present: Boolean, timeoutMs: Int): Boolean? {
        if (hasText(ctx, text) == present) return true
        if (timeoutMs == 0) return false
        return waitOrSteer { ctx.screen.waitFor(if (present) "appear" else "disappear", text, timeoutMs.toLong()) }
    }

    private suspend fun hasText(ctx: ToolContext, text: String): Boolean {
        val snapshot = ctx.session.peek() ?: return false
        return PhoneAutomationEngine.find(snapshot, PhoneAutomationEngine.Query(text = text), 1)["total"] != JsonPrimitive(0)
    }

    private fun row(index: Int, op: String, ok: Boolean, error: String?, executed: Boolean) = buildJsonObject {
        put("n", index + 1); put("op", op); put("ok", ok)
        if (!executed) put("executed", false)
        error?.let { put("error", it) }
    }

    private fun failed(error: String) = ToolExecution(buildJsonObject { put("ok", false); put("error", error) })

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
    private fun JsonObject.integer(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.boolean(key: String): Boolean? = when (this[key]) { JsonPrimitive(true) -> true; JsonPrimitive(false) -> false; else -> null }
}
