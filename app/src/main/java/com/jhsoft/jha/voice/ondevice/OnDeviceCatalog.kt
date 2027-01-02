package com.jhsoft.jha.voice.ondevice

import com.jhsoft.jha.voice.model.SttBinding
import com.jhsoft.jha.voice.model.SttProtocol
import com.jhsoft.jha.voice.model.TtsBinding
import com.jhsoft.jha.voice.model.TtsProtocol
import com.jhsoft.jha.voice.model.VoiceAccount
import com.jhsoft.jha.voice.model.VoiceCapability
import com.jhsoft.jha.voice.model.VoiceModel
import com.jhsoft.jha.voice.model.VoiceModelOrigin
import com.jhsoft.jha.voice.model.VoiceModelRef
import com.jhsoft.jha.voice.model.VoiceService

/**
 * 已安装的语音包在语音目录里的样子:固定服务 [SERVICE] 下,每个包一个模型(模型 id 就是包 id)。
 * 和其他模型一样存进目录快照(不像 android-system 那样每次临时生成),备援链、整理规则都不用特殊处理;
 * 文件不在时模型和选择照留,用到时报 [com.jhsoft.jha.voice.model.VoiceModelError.PackMissing]。
 */
object OnDeviceCatalog {
    const val SERVICE_ID = "on-device"
    val SERVICE = VoiceService(SERVICE_ID, "On-device", VoiceAccount.None)

    fun model(entry: VoicePackEntry): VoiceModel = VoiceModel(
        serviceId = SERVICE_ID,
        id = entry.id,
        displayName = entry.displayName,
        stt = if (entry.tts) null else SttBinding(SttProtocol.OnDevice, endpoint = entry.id),
        tts = if (entry.tts) {
            TtsBinding(
                TtsProtocol.OnDeviceTts,
                endpoint = entry.id,
                voice = entry.speakers.firstOrNull().orEmpty(),
                voices = entry.speakers,
            )
        } else {
            null
        },
        origin = VoiceModelOrigin.Builtin,
    )

    fun ref(packId: String): VoiceModelRef = VoiceModelRef(SERVICE_ID, packId, VoiceCapability.STT)

    fun isOnDevice(ref: VoiceModelRef): Boolean = ref.serviceId == SERVICE_ID
}
