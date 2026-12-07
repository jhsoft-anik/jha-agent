package com.jhsoft.jha.core.cap.transcribe

import com.jhsoft.jha.core.tool.AgentTool

internal object TranscribeGroup {
    val tools: List<AgentTool> = listOf(AudioTranscribe)
}
