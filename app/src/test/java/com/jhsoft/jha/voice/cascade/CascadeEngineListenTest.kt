package com.jhsoft.jha.voice.cascade

import android.content.ContextWrapper
import com.jhsoft.jha.voice.model.MemoryVoiceCatalogBackend
import com.jhsoft.jha.voice.model.SttSelection
import com.jhsoft.jha.voice.model.VoiceCatalogStore
import com.jhsoft.jha.voice.model.adapters.testPackEntry
import com.jhsoft.jha.voice.model.voiceTestEnvironment
import com.jhsoft.jha.voice.ondevice.OnDeviceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CascadeEngineListenTest {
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
}
