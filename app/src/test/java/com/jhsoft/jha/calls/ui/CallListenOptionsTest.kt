package com.jhsoft.jha.calls.ui

import com.jhsoft.jha.voice.model.SttBinding
import com.jhsoft.jha.voice.model.SttProtocol
import com.jhsoft.jha.voice.model.SttSelection
import com.jhsoft.jha.voice.model.SttSelectionController
import com.jhsoft.jha.voice.model.VoiceAccount
import com.jhsoft.jha.voice.model.VoiceCatalogSnapshot
import com.jhsoft.jha.voice.model.VoiceModel
import com.jhsoft.jha.voice.model.VoiceSelections
import com.jhsoft.jha.voice.model.VoiceService
import com.jhsoft.jha.voice.ondevice.OnDeviceCatalog
import com.jhsoft.jha.voice.ui.VoiceSource
import com.jhsoft.jha.voice.ui.voiceOptions
import com.jhsoft.jha.voice.model.VoiceCapability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI phone calls only offer cloud speech-to-text; in-app calls may fall back to an installed offline voice pack. */
class CallListenOptionsTest {
    private val pack = VoiceModel(OnDeviceCatalog.SERVICE_ID, "sense", "SenseVoice Small", stt = SttBinding(SttProtocol.OnDevice, endpoint = "sense"))
    private val cloud = VoiceModel("stt-doubao", "doubao", "Doubao", stt = SttBinding(SttProtocol.DoubaoStreaming))
    private val snapshot = VoiceCatalogSnapshot(
        services = listOf(
            SttSelectionController.SYSTEM_STT_SERVICE, OnDeviceCatalog.SERVICE,
            VoiceService("stt-doubao", "Doubao", VoiceAccount.VoiceOwned("s")),
        ),
        models = listOf(SttSelectionController.SYSTEM_STT_MODEL, pack, cloud),
    )

    @Test fun callPickersNeverOfferVoicePacks() {
        assertEquals(listOf("doubao"), callListenOptions(snapshot, emptyList()).map { it.ref.modelId })
    }

    @Test fun inAppCallsCanUseAnOfflineVoicePack() {
        val pack = OnDeviceCatalog.ref("sense")
        assertFalse(VoiceSelections(stt = SttSelection.Model(pack)).listenUnusableForCalls())
        assertFalse(VoiceSelections(stt = SttSelection.Auto).listenUnusableForCalls(installedPack = pack))
        assertTrue(VoiceSelections(stt = SttSelection.Auto).listenUnusableForCalls(installedPack = null))
        assertFalse(VoiceSelections(stt = SttSelection.Model(cloud.let { com.jhsoft.jha.voice.model.VoiceModelRef(it.serviceId, it.id, VoiceCapability.STT) })).listenUnusableForCalls())
    }

    @Test fun voicePacksAreLabelledOnDeviceOffline() {
        val option = voiceOptions(VoiceCapability.STT, snapshot, emptyList()).single { it.ref.serviceId == OnDeviceCatalog.SERVICE_ID }
        assertEquals(VoiceSource.OnDevice, option.source)
    }
}
