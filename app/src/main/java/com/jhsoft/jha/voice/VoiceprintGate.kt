package com.jhsoft.jha.voice

import com.jhsoft.jha.voiceprint.VoiceprintStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 声纹录音收集:把识别链里流过的 PCM 攒一份副本(最多 30 秒,够算一次声纹),供验证用。
 * [TeeRecorder] 从识别用的录音器分流;系统识别拿不到链内音频时用 [ParallelCapture] 自己录一份平行的。
 */
class VoiceprintCapture {
    private val lock = Any()
    private val chunks = ArrayDeque<ShortArray>()
    private var total = 0

    fun offer(chunk: ShortArray) {
        synchronized(lock) {
            chunks.addLast(chunk.copyOf())
            total += chunk.size
            while (total > MAX_SAMPLES && chunks.size > 1) {
                total -= chunks.first().size
                chunks.removeFirst()
            }
        }
    }

    fun clear() = synchronized(lock) {
        chunks.clear()
        total = 0
    }

    fun snapshot(): ShortArray = synchronized(lock) {
        val out = ShortArray(total)
        var at = 0
        chunks.forEach { chunk ->
            chunk.copyInto(out, at)
            at += chunk.size
        }
        out
    }

    companion object {
        private const val MAX_SAMPLES = 16000 * 30
    }
}

/**
 * 分流录音器:识别照常从 [inner] 拿音频,同时把每一块复制一份给 [capture]。
 * 识别链的 start/stop/cancel/level 全走 inner,块转发到自己的 channel 给流式识别用。
 */
class TeeRecorder(
    private val inner: StreamingRecorder,
    private val capture: VoiceprintCapture,
) : StreamingRecorder {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val out = Channel<ShortArray>(Channel.UNLIMITED)
    private var forwarding = false
    @Volatile private var forwardedAny = false

    override val chunks: ReceiveChannel<ShortArray> = out
    override val level: StateFlow<Float> get() = inner.level

    override fun start(): Boolean {
        val ok = inner.start()
        if (ok && !forwarding) {
            forwarding = true
            scope.launch {
                try {
                    for (chunk in inner.chunks) {
                        forwardedAny = true
                        capture.offer(chunk)
                        if (out.trySend(chunk).isFailure) break
                    }
                } catch (_: Exception) {
                    // inner 出错时识别链自己处理;转发这边跟着关。
                } finally {
                    out.close()
                }
            }
        }
        return ok
    }

    override fun stop(): ShortArray {
        val pcm = inner.stop()
        // 流式路径音频已在转发时攒进 capture;整段路径没走 chunks,才在这里补上整段。
        if (pcm.isNotEmpty() && !forwardedAny) capture.offer(pcm)
        scope.cancel()
        return pcm
    }

    override fun cancel() {
        inner.cancel()
        scope.cancel()
        out.cancel()
    }
}

/**
 * 平行录音(系统识别路径专用):识别服务自己占着麦克风,这份录音可能录到silence或根本起不来——
 * 验证时若是这种情况,上层按「没录到」放行(见 [VoiceprintGateSession] 的 allowWhenNoAudio)。
 */
class ParallelCapture {
    private val recorder = PcmRecorder()
    @Volatile private var started = false
    @Volatile private var taken: ShortArray? = null

    fun start() {
        started = recorder.start()
    }

    /** 录到的全部音频(只取一次,之后再取同一份)。 */
    fun snapshot(): ShortArray = taken ?: recorder.stop().also { taken = it }

    fun usable(): Boolean {
        val audio = taken ?: return false
        if (audio.size < 8000) return false
        var peak = 0
        for (sample in audio) {
            val v = abs(sample.toInt())
            if (v > peak) peak = v
        }
        return peak >= 500
    }

    fun cancel() {
        recorder.cancel()
        taken = null
    }

    val didStart: Boolean get() = started
}

/**
 * 声纹门:包在一次语音会话外面。开了声纹(且登记过)时:
 * - 实时草稿(Partial)不往外送(没验证过的文字不出现在输入框里);
 * - Final 到时拿这段录音验声纹,过了照发,不过换成 [SpeechFailure.VoiceNotRecognized](界面提示并丢弃)。
 * 没开声纹时是透明的。
 */
class VoiceprintGateSession(
    private val delegate: SpeechSession,
    private val store: VoiceprintStore,
    private val capture: () -> ShortArray,
    /** 平行录音那条路:压根没录到声音(被识别服务独占麦克风)时放行,不误伤主人。 */
    private val allowWhenNoAudio: Boolean = false,
    private val audioUsable: () -> Boolean = { true },
    /** 会话结束时收尾(停掉平行录音之类)。 */
    private val onTeardown: () -> Unit = {},
) : SpeechSession {

    override val live: Boolean get() = delegate.live
    override val unlimited: Boolean get() = delegate.unlimited

    override val events: Flow<SpeechEvent> = delegate.events.transform { event ->
        val enforced = store.snapshot().enforced
        when (event) {
            is SpeechEvent.Partial -> if (!enforced) emit(event)
            is SpeechEvent.Final -> {
                // 太短的应答(如「হ্যাঁ」)声纹判不准,直接放行,不误伤主人。
                if (!enforced || event.text.isBlank()) {
                    emit(event)
                } else {
                    val audio = withContext(Dispatchers.Default) { runCatching { capture() }.getOrDefault(ShortArray(0)) }
                    val accepted = when {
                        audio.size < MIN_AUDIO_SAMPLES -> true
                        audio.isEmpty() || !audioUsable() -> allowWhenNoAudio
                        else -> withContext(Dispatchers.Default) { runCatching { store.accept(audio) }.getOrDefault(false) }
                    }
                    if (accepted) emit(event) else emit(SpeechEvent.Failed(SpeechFailure.VoiceNotRecognized))
                }
            }
            else -> emit(event)
        }
    }

    override fun release() {
        onTeardown()
        delegate.release()
    }

    override fun cancel() {
        onTeardown()
        delegate.cancel()
    }

    companion object {
        /** 声纹判定最短音频(0.75 秒);更短的应答判不准,直接放行。 */
        const val MIN_AUDIO_SAMPLES = 12000
    }
}
