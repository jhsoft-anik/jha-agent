package com.jhsoft.jha.voice.cascade

import android.content.ContextWrapper
import com.jhsoft.jha.calls.CallUse
import com.jhsoft.jha.voice.model.MemoryVoiceCatalogBackend
import com.jhsoft.jha.voice.model.SttSelection
import com.jhsoft.jha.voice.model.SttSelectionController
import com.jhsoft.jha.voice.model.VoiceCatalogStore
import com.jhsoft.jha.voice.model.adapters.FakeOnDeviceBackend
import com.jhsoft.jha.voice.model.adapters.installTestPack
import com.jhsoft.jha.voice.model.adapters.testPackEntry
import com.jhsoft.jha.voice.model.voiceTestEnvironment
import com.jhsoft.jha.voice.ondevice.OnDeviceBackends
import com.jhsoft.jha.voice.ondevice.OnDeviceCatalog
import com.jhsoft.jha.voice.ondevice.VoicePackCatalog
import com.jhsoft.jha.voice.ondevice.VoicePackStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CascadeEngineListenTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun inAppCallsListenWithInstalledOnDevicePacks() {
        val catalog = VoiceCatalogStore(MemoryVoiceCatalogBackend(), migrated = true)
        catalog.installVoicePack(testPackEntry("sense"))
        val pack = OnDeviceCatalog.ref("sense")
        catalog.setSttSelection(SttSelection.Model(pack))
        catalog.setPhoneVoice(engine = null, stt = pack, tts = null, ttsVoice = "")
        val engine = CascadeEngine(ContextWrapper(null), voiceTestEnvironment(catalog))

        // 应用内通话自己送音频,能用离线语音包;AI 电话那一路不行
        assertEquals(pack, engine.listenRef(CallUse.InApp))
        assertNull(engine.listenRef(CallUse.Phone))
        assertNotEquals(StandardBlocker.NoListenModel, engine.blocker(CallUse.InApp))
        assertEquals(StandardBlocker.NoListenModel, engine.blocker(CallUse.Phone))
    }

    @Test fun autoAndSystemInAppCallsFallBackToAnInstalledPack() {
        val root = tmp.newFolder("voice-models")
        val entry = testPackEntry("sense")
        installTestPack(root, entry)
        val packs = VoicePackCatalog("https://example.invalid/release/", listOf(entry))
        val catalog = VoiceCatalogStore(MemoryVoiceCatalogBackend(), migrated = true)
        catalog.installVoicePack(entry)
        val environment = voiceTestEnvironment(
            catalog,
            voicePacks = VoicePackStore(root),
            voicePackCatalog = { packs },
            voicePackBackends = OnDeviceBackends(listOf(FakeOnDeviceBackend())),
        )
        val engine = CascadeEngine(ContextWrapper(null), environment, preferredSpeechTag = { null })

        // 默认的「自动」和「手机自带」在应用内通话里落到装好的包,不再一直要求去设置
        catalog.setSttSelection(SttSelection.Auto)
        assertEquals(OnDeviceCatalog.ref("sense"), engine.listenRef(CallUse.InApp))
        catalog.setSttSelection(SttSelection.Model(SttSelectionController.SYSTEM_STT_REF))
        assertEquals(OnDeviceCatalog.ref("sense"), engine.listenRef(CallUse.InApp))
        // AI 电话仍是云端专用
        assertNull(engine.listenRef(CallUse.Phone))
    }
}
