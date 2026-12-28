package com.jhsoft.jha.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import com.jhsoft.jha.R
import com.jhsoft.jha.core.model.ModelError
import com.jhsoft.jha.i18n.AppLanguage
import com.jhsoft.jha.i18n.tr
import com.jhsoft.jha.settings.Provider
import com.jhsoft.jha.settings.ProviderStore
import com.jhsoft.jha.settings.clientHeaders
import com.jhsoft.jha.settings.providerKey
import com.jhsoft.jha.voice.model.SttProtocol
import com.jhsoft.jha.voice.model.SttSelection
import com.jhsoft.jha.voice.model.SttSelectionController
import com.jhsoft.jha.voice.model.VoiceModelEnvironment
import com.jhsoft.jha.voice.model.VoiceModelError
import com.jhsoft.jha.voice.model.adapters.SttHooks
import com.jhsoft.jha.voice.ondevice.OnDeviceAuto
import com.jhsoft.jha.voice.ondevice.OnDeviceCatalog
import com.jhsoft.jha.voiceprint.VoiceprintStore
import kotlinx.coroutines.CancellationException

/** 界面(输入栏、悬浮胶囊)拿语音会话的地方;App 里是 [VoiceInput],界面测试换成假的。 */
interface VoiceSource {
    fun spec(): SpeechEngineSpec
    fun start(language: String? = null): SpeechSession
}

/**
 * 语音输入的入口:对话页输入框和悬浮胶囊只经这里拿会话。
 * 迁移前沿用旧选择;迁移后由同一目录解析显式模型,不再按服务商或模型名选择实现。
 */
class VoiceInput(
    context: Context,
    private val settings: SpeechSettings,
    private val providers: ProviderStore,
    private val transcriber: (Provider) -> Transcriber = { p -> Transcriber(ProviderStore.modelHttp, providers.clientHeaders(p)) },
    private val voiceModels: VoiceModelEnvironment = VoiceModelEnvironment.get(context),
    private val systemCapability: () -> SystemCapability = {
        SystemSpeech.capability(context, settings.systemSilent.value)
    },
    private val systemCompatibility: () -> Boolean = { SystemSpeech.serviceCompatibility() },
    /** 「自动」在手机自带识别不能用时退到哪个已安装的语音包(按识别语言挑);没有为 null。 */
    private val autoPack: (speechTag: String?) -> String? = { tag -> OnDeviceAuto.installedPack(voiceModels, tag) },
    /** 没指定识别语言时用的语言:跟 App 界面语言。 */
    private val appSpeechTag: () -> String = { SystemSpeech.speechTag(AppLanguage.current(context)) },
    private val voiceprintStore: () -> VoiceprintStore = { VoiceprintStore.get(context) },
) : VoiceSource {
    private val context = context.applicationContext

    /** 界面先问一下能不能用、用的是哪个(卡片顶上那个小标签)。 */
    override fun spec(): SpeechEngineSpec {
        if (!voiceModels.stt.migrated) return legacySpec()
        return try {
            migratedSpec(appSpeechTag)
        } catch (error: VoiceModelError) {
            SpeechEngineSpec.Unavailable(onDeviceWhy(error) ?: SpeechEngineSpec.Why.ProviderGone)
        }
    }

    /**
     * 本机语音包用不了时界面该说的原因:没装是「需要下载」(下好后不用重新选),设备跑不了照实说;
     * 别的错误返回 null,照原来的处理。
     */
    private fun onDeviceWhy(error: Throwable): SpeechEngineSpec.Why? = when {
        error is VoiceModelError.PackMissing -> SpeechEngineSpec.Why.VoicePackMissing
        error is VoiceModelError.Unsupported && error.protocol == SttProtocol.OnDevice.name ->
            SpeechEngineSpec.Why.OnDeviceUnsupported
        else -> null
    }

    private fun legacySpec(): SpeechEngineSpec =
        SpeechResolver.resolve(settings.choice.value, systemCapability(), providers.providers.value)

    /** [speechTag] 只在「自动」要挑语音包时才取(取界面语言要碰系统)。 */
    private fun migratedSpec(speechTag: () -> String?): SpeechEngineSpec {
        if (voiceModels.stt.catalog.state.value.error != null) {
            throw VoiceModelError.IncompleteConfig("Voice catalog is not readable")
        }
        return when (val selection = voiceModels.stt.current()) {
            SttSelection.Auto -> {
                val system = systemCapability()
                // 自带识别能用时不去看语音包:不让「自动」悄悄换成离线模型
                val pack = if (system.usable) null else autoPack(speechTag())
                SpeechResolver.resolve(SpeechChoice.Auto, system, emptyList(), pack)
            }
            SttSelection.Off -> SpeechEngineSpec.Unavailable(SpeechEngineSpec.Why.Off)
            is SttSelection.Model -> if (selection.ref == SttSelectionController.SYSTEM_STT_REF) {
                SpeechResolver.resolve(SpeechChoice.System, systemCapability(), emptyList())
            } else {
                voiceModels.stt.spec(selection.ref)
            }
        }
    }

    /**
     * 开一次会话,按下时调(要在主线程)。[language] 是识别语言(BCP-47);null 跟 App 界面语言(自建流式识别不看它,用服务自己设的语言)。
     * 没有录音权限、引擎用不了时,给出只发一个 Failed 的会话,界面按同一套处理。
     */
    override fun start(language: String?): SpeechSession =
        if (voiceModels.stt.migrated) startMigrated(language) else startLegacy(language)

    private fun startMigrated(language: String?): SpeechSession {
        val tag by lazy { language ?: appSpeechTag() }
        val spec = try {
            migratedSpec { tag }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onDeviceWhy(error)?.let { return FailedSession(SpeechFailure.Unavailable(it)) }
            return FailedSession(SpeechFailure.Provider(VoiceModelError.from(error)))
        }
        if (spec is SpeechEngineSpec.Unavailable) return FailedSession(SpeechFailure.Unavailable(spec.why))
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return FailedSession(SpeechFailure.NoPermission)
        }
        val selection = voiceModels.stt.current()
        val ref = when (selection) {
            // 自动退到语音包时用 spec 挑好的那个(同一个识别语言挑的),否则是手机自带识别
            SttSelection.Auto -> (spec as? SpeechEngineSpec.OnDevice)?.let { OnDeviceCatalog.ref(it.packId) }
                ?: SttSelectionController.SYSTEM_STT_REF
            SttSelection.Off -> return FailedSession(SpeechFailure.Unavailable(SpeechEngineSpec.Why.Off))
            is SttSelection.Model -> selection.ref
        }
        // 声纹开着时:模型路经分流录音器拿到音频验声纹;系统路拿不到链内音频,平行录一份(录不到放行)。
        // 测试里可能没有真机环境(取不到 store),那就当没开,不挡原来的路。
        val vpStore = runCatching { voiceprintStore() }.getOrNull()
        val vpEnforced = vpStore?.snapshot()?.enforced == true
        var vpCapture: VoiceprintCapture? = null
        var vpParallel: ParallelCapture? = null
        val hooks = if (ref == SttSelectionController.SYSTEM_STT_REF) {
            if (vpEnforced) vpParallel = ParallelCapture().also { it.start() }
            SttHooks(
                onNoResponse = settings::noteSystemSilent,
                onAnswered = settings::noteSystemAnswered,
                systemCapability = systemCapability(),
                rememberedService = settings.systemService,
                compatibility = systemCompatibility(),
                serviceWithoutMic = { named, onDevice -> SpeechServiceMic.missing(context, named, onDevice) },
            )
        } else if (vpEnforced) {
            val capture = VoiceprintCapture()
            vpCapture = capture
            SttHooks(recorder = TeeRecorder(PcmRecorder(streaming = true), capture))
        } else {
            SttHooks()
        }
        return try {
            // 自动不用备援链:它自己在自带识别和语音包之间挑
            val backups = if (selection == SttSelection.Auto) emptyList() else voiceModels.stt.backupsFor(ref)
            val session = voiceModels.stt.start(context, ref, tag, hooks, backups)
            val parallel = vpParallel
            val capture = vpCapture
            when {
                parallel != null && vpStore != null -> VoiceprintGateSession(
                    session, vpStore, parallel::snapshot,
                    allowWhenNoAudio = true, audioUsable = parallel::usable, onTeardown = parallel::cancel,
                )
                capture != null && vpStore != null -> VoiceprintGateSession(session, vpStore, capture::snapshot)
                else -> session
            }
        } catch (error: CancellationException) {
            vpParallel?.cancel()
            throw error
        } catch (error: Exception) {
            vpParallel?.cancel()
            FailedSession(SpeechFailure.Provider(VoiceModelError.from(error)))
        }
    }

    private fun startLegacy(language: String?): SpeechSession {
        val spec = legacySpec()
        if (spec is SpeechEngineSpec.Unavailable) return FailedSession(SpeechFailure.Unavailable(spec.why))
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return FailedSession(SpeechFailure.NoPermission)
        }
        val tag = language ?: SystemSpeech.speechTag(AppLanguage.current(context))
        // 声纹(同迁移路):开了就经分流录音器拿音频,系统路平行录一份。
        val vpStore = runCatching { voiceprintStore() }.getOrNull()
        val vpEnforced = vpStore?.snapshot()?.enforced == true
        fun tee(streaming: Boolean, unbounded: Boolean = false): Pair<StreamingRecorder, VoiceprintCapture?> {
            val recorder: StreamingRecorder = PcmRecorder(streaming = streaming, unbounded = unbounded)
            if (!vpEnforced) return recorder to null
            val capture = VoiceprintCapture()
            return TeeRecorder(recorder, capture) to capture
        }
        fun gate(session: SpeechSession, capture: VoiceprintCapture?): SpeechSession =
            if (capture == null || vpStore == null) session else VoiceprintGateSession(session, vpStore, capture::snapshot)
        return when (spec) {
            is SpeechEngineSpec.Doubao -> {
                val credentials = settings.doubaoCredentials()
                    ?: return FailedSession(SpeechFailure.Unavailable(SpeechEngineSpec.Why.DoubaoNotConfigured))
                val (recorder, capture) = tee(streaming = true)
                gate(DoubaoSpeech(recorder, { DoubaoTransport().connect(credentials, spec.resourceId) }), capture)
            }
            is SpeechEngineSpec.FunAsr -> {
                val (recorder, capture) = tee(streaming = true, unbounded = true)
                gate(LiveSpeech(recorder, FunAsrProtocol(spec.language), { LiveAsrTransport().connect(spec.url) }), capture)
            }
            is SpeechEngineSpec.Bailian -> {
                val key = settings.bailianKey(spec.region)
                    ?: return FailedSession(SpeechFailure.Unavailable(SpeechEngineSpec.Why.BailianNotConfigured))
                val (recorder, capture) = tee(streaming = true, unbounded = true)
                gate(LiveSpeech(recorder, BailianProtocol(spec.model, spec.language), {
                    LiveAsrTransport().connect(spec.region.endpoint(spec.workspace), mapOf("Authorization" to "Bearer $key"))
                }), capture)
            }
            is SpeechEngineSpec.System -> {
                val compatibility = SystemSpeech.serviceCompatibility()
                val parallel = if (vpEnforced) ParallelCapture().also { it.start() } else null
                val session = SystemSpeechSession(
                    context, spec.onDevice, tag,
                    onNoResponse = settings::noteSystemSilent, onAnswered = settings::noteSystemAnswered,
                    attempts = SystemSpeech.attempts(context, settings.systemService, compatibility),
                    compatibility = compatibility,
                    serviceWithoutMic = { named, onDevice -> SpeechServiceMic.missing(context, named, onDevice) },
                )
                if (parallel == null || vpStore == null) session else VoiceprintGateSession(
                    session, vpStore, parallel::snapshot,
                    allowWhenNoAudio = true, audioUsable = parallel::usable, onTeardown = parallel::cancel,
                )
            }
            is SpeechEngineSpec.Provider -> {
                val iso = SystemSpeech.isoCode(tag)
                val (recorder, capture) = tee(streaming = false)
                gate(ProviderSpeech(recorder, { wav ->
                    val provider = providers.provider(spec.provider.id)
                        ?: throw ModelError.BadResponse(tr(R.string.voice_unavailable_provider_gone))
                    transcriber(provider).transcribe(provider, providers.providerKey(provider.id), spec.model, spec.method, wav, iso)
                }), capture)
            }
            is SpeechEngineSpec.Unavailable -> FailedSession(SpeechFailure.Unavailable(spec.why))
            // Vendor and on-device recognition exist only in the catalog path; the legacy path never resolves to them.
            is SpeechEngineSpec.Vendor, is SpeechEngineSpec.OnDevice ->
                FailedSession(SpeechFailure.Unavailable(SpeechEngineSpec.Why.SystemGone))
        }
    }
}
