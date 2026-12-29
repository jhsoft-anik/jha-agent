package com.jhsoft.jha.hotword

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.jhsoft.jha.R
import com.jhsoft.jha.i18n.tr
import com.jhsoft.jha.ui.MainActivity
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 「Junior」唤醒词:前台服务里用 sherpa-onnx 的 KeywordSpotter 持续听麦克风(离线小模型,assets/hotword/),
 * 听到就停服务、打开应用内语音通话。只有设置里打开时才跑,通知常驻表明在听。
 * 麦克风只在这条识别链里用:16k 单声道、每 100ms 一帧喂流。
 */
class HotwordService : Service() {
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr(R.string.hotword_notification_title))
            .setContentText(tr(R.string.hotword_notification_text))
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 7920,
                    Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            val type = if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        if (!running.compareAndSet(false, true)) return START_STICKY
        worker = Thread({ listenLoop() }, "jha-hotword").apply { start() }
        return START_STICKY
    }

    override fun onDestroy() {
        running.set(false)
        worker?.interrupt()
        worker = null
        super.onDestroy()
    }

    private fun listenLoop() {
        var recorder: AudioRecord? = null
        var spotter: KeywordSpotter? = null
        var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null
        try {
            val config = KeywordSpotterConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = "$ASSET_DIR/$ENCODER",
                        decoder = "$ASSET_DIR/$DECODER",
                        joiner = "$ASSET_DIR/$JOINER",
                    ),
                    tokens = "$ASSET_DIR/tokens.txt",
                    numThreads = 1,
                ),
                keywordsFile = "$ASSET_DIR/keywords.txt",
            )
            spotter = KeywordSpotter(assetManager = assets, config = config)
            stream = spotter.createStream()
            val liveStream = stream
            val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, FRAME_SAMPLES * 2),
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                Log.w(TAG, "audio recorder not initialized")
                return
            }
            recorder.startRecording()
            val frame = ShortArray(FRAME_SAMPLES)
            // 最近几秒音频留一份:唤醒词响了要先验是不是登记过的人(声纹开了才验)。
            val capture = com.jhsoft.jha.voice.VoiceprintCapture()
            val voiceprints = com.jhsoft.jha.voiceprint.VoiceprintStore.get(this)
            while (running.get()) {
                val read = recorder.read(frame, 0, frame.size)
                if (read <= 0) continue
                capture.offer(frame.copyOf(read))
                val floats = FloatArray(read) { frame[it] / 32768f }
                liveStream.acceptWaveform(floats, SAMPLE_RATE)
                while (spotter.isReady(liveStream) && running.get()) {
                    spotter.decode(liveStream)
                    val result = spotter.getResult(liveStream)
                    if (result.keyword.isNotBlank()) {
                        if (voiceprints.snapshot().enforced) {
                            val audio = capture.snapshot()
                            val accepted = audio.size < com.jhsoft.jha.voice.VoiceprintGateSession.MIN_AUDIO_SAMPLES ||
                                runCatching { voiceprints.accept(audio) }.getOrDefault(false)
                            if (!accepted) {
                                Log.i(TAG, "hotword rejected by voiceprint")
                                notifyRejected()
                                spotter.reset(liveStream)
                                capture.clear()
                                continue
                            }
                        }
                        Log.i(TAG, "hotword detected: ${result.keyword}")
                        onDetected()
                        return
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "hotword loop ended", t)
        } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            runCatching { stream?.release() }
            runCatching { spotter?.release() }
            running.set(false)
            stopSelf()
        }
    }

    /** 声纹没过:发一条小通知说没认出,不开语音通话,继续听。 */
    private fun notifyRejected() {
        val manager = getSystemService(NotificationManager::class.java)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr(R.string.voiceprint_not_recognized))
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(7921, notification) }
    }

    private fun onDetected() {
        // JUNIOR OS home is already in front: listen in place there instead
        // of pulling the full voice-call screen over the launcher.
        if (com.jhsoft.jha.ui.launcher.JuniorLauncherActivity.foreground) {
            val launcherIntent = Intent(this, com.jhsoft.jha.ui.launcher.JuniorLauncherActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(com.jhsoft.jha.ui.launcher.JuniorLauncherActivity.EXTRA_LISTEN_FROM_HOTWORD, true)
            runCatching { startActivity(launcherIntent) }
            return
        }
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_VOICE_CALL, true)
        startActivity(intent)
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, tr(R.string.hotword_notification_title), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        private const val TAG = "JhaHotword"
        private const val CHANNEL = "hotword"
        private const val NOTIFICATION_ID = 7919
        private const val SAMPLE_RATE = 16000
        private const val FRAME_SAMPLES = 1600

        private const val ASSET_DIR = "hotword"
        private const val ENCODER = "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
        private const val DECODER = "decoder-epoch-12-avg-2-chunk-16-left-64.onnx"
        private const val JOINER = "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, HotwordService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, HotwordService::class.java))
        }

        fun isRunning(context: Context): Boolean {
            val manager = context.getSystemService(android.app.ActivityManager::class.java)
            return manager.getRunningServices(Int.MAX_VALUE).any {
                it.service.className == ComponentName(context, HotwordService::class.java).className
            }
        }
    }
}
