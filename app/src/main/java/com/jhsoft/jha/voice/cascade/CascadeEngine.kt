package com.jhsoft.jha.voice.cascade

import android.content.Context
import android.util.Log
import com.jhsoft.jha.core.agent.Turn
import com.jhsoft.jha.core.frontdesk.DeskBackground
import com.jhsoft.jha.core.frontdesk.LlmBrain
import com.jhsoft.jha.core.model.ChatModel
import com.jhsoft.jha.core.model.ToolSpec
import com.jhsoft.jha.core.model.TtsCapabilities
import com.jhsoft.jha.core.model.TtsRequest
import com.jhsoft.jha.core.model.usage.ConversationMeter
import com.jhsoft.jha.calls.CallLanguage
import com.jhsoft.jha.frontdesk.deskModel
import com.jhsoft.jha.settings.VoiceSettings
import com.jhsoft.jha.voice.Pcm16
import com.jhsoft.jha.voice.model.CallEngine
import com.jhsoft.jha.voice.model.SttSelection
import com.jhsoft.jha.voice.model.SttSelectionController
import com.jhsoft.jha.voice.model.VoiceErrorCategory
import com.jhsoft.jha.voice.model.VoiceModelEnvironment
import com.jhsoft.jha.voice.model.VoiceModelError
import com.jhsoft.jha.voice.model.VoiceModelRef
import com.jhsoft.jha.voice.model.VoiceSelections
import com.jhsoft.jha.voice.model.adapters.SttHooks
import com.jhsoft.jha.voice.ondevice.OnDeviceAuto
import com.jhsoft.jha.voice.ondevice.OnDeviceCatalog
import java.util.Locale

/** Which call is asking: the in-app voice call or an AI phone call (which may have its own models). */
enum class CallUse { InApp, Phone }

/** Why a standard call cannot start; each one has a settings page that fixes it. */
enum class StandardBlocker { NoListenModel, ListenNotConfigured, NoSpeakModel, SpeakNotConfigured, NoThinkModel }

/**
 * Builds standard (listen → think → speak) calls from the voice selections. An in-app call feeds its own audio, so it
 * can listen with an installed on-device voice pack; an AI phone call cannot, and listens with a service model.
 */
class CascadeEngine(
    private val context: Context,
    private val environment: VoiceModelEnvironment = VoiceModelEnvironment.get(context),
    /** 没给识别语言时按哪种语言挑离线语音包(通话语言,没单独选时跟界面语言);测试里可换成固定值。 */
    private val preferredSpeechTag: () -> String? = { CallLanguage.speechTag(context) },
) {
    private val selections: VoiceSelections get() = environment.catalog.state.value.selections

    fun engine(use: CallUse): CallEngine = when (use) {
        CallUse.InApp -> selections.resolvedEngine
        CallUse.Phone -> selections.resolvedCallEngine
    }

    /**
     * 通话听写用哪个模型。AI 电话只能听云端:手机自带识别和本机语音包都处理不了电话那一路音频。
     * 应用内通话的声音由 App 自己录、自己送进识别,所以能用装好的本机语音包(松手后整段转写,会慢一点);
     * 「自动」和「手机自带」没有别的选择时落到装好的离线包,一个都没装才得到 [StandardBlocker.NoListenModel]。
     */
    fun listenRef(use: CallUse): VoiceModelRef? {
        val selected = (selections.stt as? SttSelection.Model)?.ref
        // 没给识别语言时按界面语言挑包(孟加拉语界面优先孟加拉语包),别落到系统语言
        val installedPack = { OnDeviceAuto.installedPack(environment, preferredSpeechTag())?.let(OnDeviceCatalog::ref) }
        return when (use) {
            CallUse.InApp -> when (val stt = selections.stt) {
                is SttSelection.Model ->
                    stt.ref.takeUnless { it == SttSelectionController.SYSTEM_STT_REF } ?: installedPack()
                SttSelection.Auto -> installedPack()
                SttSelection.Off -> null
            }
            CallUse.Phone -> when (val own = selections.callStt) {
                null -> selected?.takeIf { it != SttSelectionController.SYSTEM_STT_REF && !OnDeviceCatalog.isOnDevice(it) }
                // AI 电话自己选的是语音包:照实说没有可用的,不悄悄改用语音输入那一个
                else -> own.takeUnless(OnDeviceCatalog::isOnDevice)
            }
        }
    }

    fun speakRef(use: CallUse): VoiceModelRef? = when (use) {
        CallUse.InApp -> selections.tts
        CallUse.Phone -> selections.callTts ?: selections.tts
    }

    /** The phone's own voice when calls have their own speak model, else the voice chosen for reading aloud. */
    private fun voice(use: CallUse): String? =
        selections.callTtsVoice.takeIf { use == CallUse.Phone && selections.callTts != null && it.isNotBlank() }
            ?: VoiceSettings.get(context).state.value.voice.takeIf { it.isNotBlank() && !(use == CallUse.Phone && selections.callTts != null) }

    /** 和前台用同一个思考模型(见 [deskModel])。 */
    private fun thinkModel(): ChatModel? = deskModel(context)

    /** The first thing missing, or null when a standard call can start. Reads no secrets. */
    fun blocker(use: CallUse): StandardBlocker? {
        val listen = listenRef(use) ?: return StandardBlocker.NoListenModel
        if (!configured(listen)) return StandardBlocker.ListenNotConfigured
        val speak = speakRef(use) ?: return StandardBlocker.NoSpeakModel
        if (!configured(speak)) return StandardBlocker.SpeakNotConfigured
        if (thinkModel() == null) return StandardBlocker.NoThinkModel
        return null
    }

    private fun configured(ref: VoiceModelRef): Boolean = runCatching {
        val snapshot = environment.catalog.state.value
        val service = snapshot.services.firstOrNull { it.id == ref.serviceId } ?: return false
        snapshot.models.any { it.serviceId == ref.serviceId && it.id == ref.modelId } &&
            environment.accountResolver.credentialsConfigured(service)
    }.getOrDefault(false)

    /**
     * Opens a standard call. [instructions] are the call's own rules (phone policy, or the in-app voice rules);
     * [tools] are offered to the thinking model and surface as function calls. Throws [VoiceModelError] when
     * something is missing. [prior] seeds the thinking model's history with the conversation so far (only when the
     * brain has none yet); [background] is fetched before every model call (the front desk's task board and memory).
     */
    fun open(
        use: CallUse,
        instructions: String,
        tools: List<ToolSpec>,
        language: String?,
        prior: List<Turn> = emptyList(),
        background: DeskBackground? = null,
        meter: ConversationMeter? = null,
    ): CascadeVoiceSession {
        blocker(use)?.let { throw VoiceModelError.IncompleteConfig("Standard call is not ready: $it") }
        val listen = listenRef(use)!!
        val speakRef = speakRef(use)!!
        val think = thinkModel() ?: throw VoiceModelError.IncompleteConfig("No chat model")
        // 选的就是朗读/语音输入那一个时带上它的备援链(见 backupsFor),AI 电话自己另选的不带
        val tts = environment.tts.createSpeaker(context, speakRef, TtsCapabilities())
        // 备援链里的本机语音包通话也不用
        val listenBackups = environment.stt.backupsFor(listen).filterNot(OnDeviceCatalog::isOnDevice)
        val voice = voice(use)
        val speed = VoiceSettings.get(context).state.value.speed.takeIf { it > 0f && it != 1f }
        // 口语说明只放一次:前台的口语提示词自己已经带着。
        val spokenStyle = if (instructions.startsWith(LlmBrain.SPOKEN_STYLE)) instructions else LlmBrain.SPOKEN_STYLE + "\n\n" + instructions
        // 通话语言和界面语言可以不同;明确告诉模型用哪一种,否则它会跟着界面提示词的语言走。
        val languageName = language?.takeIf { it.isNotBlank() }?.let {
            Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH).takeIf(String::isNotBlank)
        }
        val system = if (languageName != null) {
            spokenStyle + "\n\nSpeak and reply in $languageName unless the user explicitly asks for another language."
        } else spokenStyle
        val brain = LlmBrain(think, system, tools, background = background, log = { Log.w(TAG, it) }, recordRequest = use == CallUse.InApp)
        brain.seed(prior)
        val s = selections
        // 声纹门只管应用内通话(自己对着手机说话);AI 电话那头本来就是别人,不验。
        val voiceprints = com.jhsoft.jha.voiceprint.VoiceprintStore.get(context)
        val voiceGate: (suspend (ShortArray) -> Boolean)? = if (use == CallUse.InApp && voiceprints.snapshot().enforced) {
            { audio -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { voiceprints.accept(audio) } }
        } else null
        return CascadeVoiceSession(
            brain = brain,
            listen = { feed -> environment.stt.start(context, listen, language, SttHooks(recorder = feed), listenBackups) },
            speak = { text ->
                val response = tts.synthesize(TtsRequest(text, voice = voice, speed = speed, format = "wav", language = language))
                val wav = Pcm16.parseWav(response.bytes)
                    ?: throw VoiceModelError.Protocol(VoiceErrorCategory.UNSUPPORTED, "Speech is not WAV audio")
                CascadeVoiceSession.PcmAudioOut(Pcm16.toBytes(wav.samples), wav.sampleRate)
            },
            silenceMs = s.silenceMs.coerceIn(VoiceSelections.MIN_SILENCE_MS, VoiceSelections.MAX_SILENCE_MS),
            bargeIn = s.bargeIn,
            meter = meter,
            voiceprintGate = voiceGate,
            voiceprintRejectionText = if (voiceGate != null) com.jhsoft.jha.i18n.tr(com.jhsoft.jha.R.string.voiceprint_not_recognized) else "",
            emptyTranscriptHint = com.jhsoft.jha.i18n.tr(com.jhsoft.jha.R.string.voice_no_match),
        )
    }

    private companion object {
        const val TAG = "MikaCascade"
    }
}
