package com.jhsoft.jha

import com.jhsoft.jha.core.action.ActionExecutor
import com.jhsoft.jha.core.action.ActionRecorder
import com.jhsoft.jha.core.action.Origin
import com.jhsoft.jha.core.action.execution
import com.jhsoft.jha.core.safety.guard.OperationGuards
import com.jhsoft.jha.core.model.Part
import com.jhsoft.jha.core.run.record.RunSink
import com.jhsoft.jha.core.tool.ToolDispatcher
import com.jhsoft.jha.core.tool.ToolExecution

/** 设备测试里直接做一个工具调用:和产品一样经执行入口(不配确认关卡,不等锁屏)。 */
suspend fun ToolDispatcher.runAction(call: Part.ToolCall): ToolExecution =
    ActionExecutor(this, OperationGuards(), null, gate = {}, recorder = ActionRecorder(RunSink.NONE)).run(call, Origin.Model(0)).execution()
