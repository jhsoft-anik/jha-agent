package com.jhsoft.jha.voice.model.adapters

import android.content.Context
import com.jhsoft.jha.core.model.TtsCapabilities
import com.jhsoft.jha.core.model.TtsModel
import com.jhsoft.jha.settings.ChatLanguage
import com.jhsoft.jha.voice.AndroidSystemTtsEngine
import com.jhsoft.jha.voice.SystemTtsEngine
import com.jhsoft.jha.voice.SystemTtsModel
import com.jhsoft.jha.voice.model.ResolvedVoiceModel
import com.jhsoft.jha.voice.model.TtsProtocol
import com.jhsoft.jha.voice.model.VoiceCapability
import com.jhsoft.jha.voice.model.VoiceModelError
import java.io.File

/**
 * 内置 Android 系统 TTS:一次合成一个完整 WAV,非流式,能力声明不交给云端或第二套播放路径。
 * 用哪个引擎看绑定里的 [com.jhsoft.jha.voice.model.TtsBinding.engine](空 = 手机默认引擎)。
 */
class AndroidSystemTtsAdapter(
    private val engineFactory: (context: Context, enginePackage: String?) -> SystemTtsEngine =
        { context, enginePackage -> AndroidSystemTtsEngine(context, enginePackage) },
) : TtsAdapter {
    override val protocol = TtsProtocol.AndroidSystem

    override fun create(context: Context, model: ResolvedVoiceModel, capabilities: TtsCapabilities): TtsModel {
        val binding = model.model.tts ?: throw VoiceModelError.Unsupported(VoiceCapability.TTS)
        if (binding.protocol != protocol) throw VoiceModelError.Unsupported(VoiceCapability.TTS, binding.protocol.name)
        val app = context.applicationContext
        val engine = binding.engine.trim().ifEmpty { null }
        return SystemTtsModel(
            context = app,
            engineFactory = { engineFactory(it, engine) },
            // 没指定语言时按聊天语言选系统音色(聊天选了孟加拉语就用孟加拉语声音读,界面语言只兜底)
            resolvedLanguage = { ChatLanguage.resolved(app) },
            outputDir = { File(app.cacheDir, "voice") },
            maxChars = capabilities.maxChars,
        )
    }
}
