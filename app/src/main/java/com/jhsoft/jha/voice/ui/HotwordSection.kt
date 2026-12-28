package com.jhsoft.jha.voice.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import com.jhsoft.jha.R
import com.jhsoft.jha.hotword.HotwordService
import com.jhsoft.jha.i18n.tr
import com.jhsoft.jha.settings.VoiceSettings
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.MikaSwitch
import com.jhsoft.jha.ui.theme.MikaIcons

/**
 * 「Junior」唤醒词开关:开 → 请求麦克风权限(没给过才问)→ 起前台服务常驻听;关 → 停服务。
 * 识别全程离线(小模型随包),通知栏会一直显示在听。
 */
@Composable
internal fun HotwordSection() {
    val context = LocalContext.current
    val settings = remember { VoiceSettings.get(context) }
    val state by settings.state.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            settings.setHotwordEnabled(true)
            HotwordService.start(context)
        }
    }

    fun setOn(on: Boolean) {
        if (!on) {
            settings.setHotwordEnabled(false)
            HotwordService.stop(context)
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            settings.setHotwordEnabled(true)
            HotwordService.start(context)
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    GroupCard(note = tr(R.string.hotword_sub)) {
        ListRow(
            MikaIcons.Mic, tr(R.string.hotword_title), first = true,
            onClick = { setOn(!state.hotwordEnabled) },
        ) {
            MikaSwitch(state.hotwordEnabled, ::setOn, Modifier.testTag("hotword-switch"))
        }
    }
}
