package com.jhsoft.jha.settings

import com.jhsoft.jha.core.workspace.AtomicFiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * 询问 / 自主(新任务开工时取它),存成一个小 JSON 文件;读不懂按询问。
 * 先写临时文件再改名,写一半断电不会留下坏文件。
 */
class ApprovalStore(private val file: File) {
    private val _autonomous: MutableStateFlow<Boolean>
    private val _trustedApps: MutableStateFlow<Set<String>>

    init {
        val o = runCatching { Json.parseToJsonElement(file.readText()) as? JsonObject }.getOrNull()
        _autonomous = MutableStateFlow((o?.get("autonomous") as? JsonPrimitive)?.booleanOrNull ?: false)
        _trustedApps = MutableStateFlow(
            (o?.get("trustedApps") as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
                ?.toSet().orEmpty(),
        )
    }

    /** 自主模式:打开时连付款也不先问你(询问时只有付款先问)。换它请走 [ApprovalControl.setAutonomous],正在跑的任务才会跟着换。 */
    val autonomous: StateFlow<Boolean> = _autonomous.asStateFlow()

    /** 安全总管可信 App(包名):在这些 App 里发送/提交不再逐次问,付款和删除仍问。 */
    val trustedApps: StateFlow<Set<String>> = _trustedApps.asStateFlow()

    @Synchronized fun setAutonomous(on: Boolean) {
        _autonomous.value = on
        save()
    }

    @Synchronized fun setTrustedApp(pkg: String, trusted: Boolean) {
        val clean = pkg.trim()
        if (clean.isEmpty()) return
        _trustedApps.value = if (trusted) _trustedApps.value + clean else _trustedApps.value - clean
        save()
    }

    @Synchronized private fun save() {
        file.parentFile?.mkdirs()
        AtomicFiles.write(file, buildJsonObject {
            put("autonomous", _autonomous.value)
            put("trustedApps", kotlinx.serialization.json.buildJsonArray {
                _trustedApps.value.sorted().forEach { add(JsonPrimitive(it)) }
            })
        }.toString(), durable = false)
    }
}
