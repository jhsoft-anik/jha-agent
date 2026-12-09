package com.jhsoft.jha.settings.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.jhsoft.jha.R
import com.jhsoft.jha.i18n.tr
import com.jhsoft.jha.voiceprint.VoiceprintSensitivity
import com.jhsoft.jha.voice.PcmRecorder
import com.jhsoft.jha.about.DownloadPhase
import com.jhsoft.jha.voiceprint.SpeakerEmbedder
import com.jhsoft.jha.voiceprint.VoiceprintModelInstaller
import com.jhsoft.jha.voiceprint.VoiceprintStore
import com.jhsoft.jha.ui.components.ButtonKind
import com.jhsoft.jha.ui.components.FooterNote
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.MikaButton
import com.jhsoft.jha.ui.components.MikaSwitch
import com.jhsoft.jha.ui.components.MikaTextField
import com.jhsoft.jha.ui.components.PageScaffold
import com.jhsoft.jha.ui.components.RadioRow
import com.jhsoft.jha.ui.components.RowValue
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置 › 高级 › 声纹:登记过的声音(自己 + 家人)才能用语音输入/应用内通话/「Junior」唤醒词。
 * 登记流程:填名字 → 照着三句短句各录一段 → 本地算声纹存下。测试录一段即时看匹配分。
 * 开关打开但还没登记任何声音时不生效,先登记。
 */
@Composable
fun VoiceprintScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { VoiceprintStore.get(context) }
    val state by store.state.collectAsState()
    val scope = rememberCoroutineScope()
    val recorder = remember { PcmRecorder() }
    var recording by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val utterances = remember { mutableStateListOf<ShortArray>() }
    var testResult by remember { mutableStateOf<String?>(null) }
    var needEnroll by remember { mutableStateOf(false) }
    val c = MikaTheme.colors
    // 模型按需下载:打开这页就开始下(已装好/正在下则跳过),进度好了界面自动解锁登记。
    val modelProgress by VoiceprintModelInstaller.progress(context).collectAsState()
    val modelReady = modelProgress.phase == DownloadPhase.Ready || SpeakerEmbedder.isInstalled(context)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!SpeakerEmbedder.isInstalled(context)) VoiceprintModelInstaller.ensureAsync(context)
    }

    DisposableEffect(Unit) {
        onDispose { recorder.cancel() }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recorder.start().also { recording = it }
    }

    fun toggleRecord(onRecorded: (ShortArray) -> Unit) {
        if (recording) {
            recording = false
            scope.launch {
                val pcm = withContext(Dispatchers.IO) { recorder.stop() }
                if (pcm.isNotEmpty()) onRecorded(pcm)
            }
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            recording = recorder.start()
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun setEnabled(on: Boolean) {
        if (on && state.profiles.isEmpty()) {
            needEnroll = true
            return
        }
        needEnroll = false
        store.setEnabled(on)
    }

    PageScaffold(stringResource(R.string.voiceprint_title), onBack) {
        if (!modelReady) {
            GroupCard {
                ListRow(
                    MikaIcons.Download, stringResource(R.string.voiceprint_model_missing), first = true,
                    subtitle = when {
                        modelProgress.phase == DownloadPhase.Downloading && modelProgress.totalBytes > 0 ->
                            stringResource(
                                R.string.about_update_progress,
                                (modelProgress.doneBytes * 100 / modelProgress.totalBytes).toInt(),
                            )
                        modelProgress.phase == DownloadPhase.Failed -> stringResource(R.string.voiceprint_model_failed)
                        else -> null
                    },
                    modifier = Modifier.testTag("voiceprint-model-row"),
                )
                if (modelProgress.phase == DownloadPhase.Failed) {
                    MikaButton(
                        stringResource(R.string.about_update_retry),
                        { VoiceprintModelInstaller.ensureAsync(context) },
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).testTag("voiceprint-model-retry"),
                        kind = ButtonKind.Secondary,
                    )
                }
            }
        }
        GroupLabel(stringResource(R.string.voiceprint_title))
        GroupCard(note = stringResource(R.string.voiceprint_sub)) {
            ListRow(
                MikaIcons.Mic, stringResource(R.string.voiceprint_enable), first = true,
                onClick = { setEnabled(!state.enabled) },
            ) {
                MikaSwitch(state.enabled, ::setEnabled, Modifier.testTag("voiceprint-switch"))
            }
            if (state.enabled) {
                VoiceprintSensitivity.entries.forEachIndexed { i, sensitivity ->
                    RadioRow(
                        stringResource(
                            when (sensitivity) {
                                VoiceprintSensitivity.Chill -> R.string.voiceprint_chill
                                VoiceprintSensitivity.Normal -> R.string.voiceprint_normal
                                VoiceprintSensitivity.Strict -> R.string.voiceprint_strict
                            },
                        ),
                        selected = state.sensitivity == sensitivity,
                        onClick = { store.setSensitivity(sensitivity) },
                        subtitle = stringResource(
                            when (sensitivity) {
                                VoiceprintSensitivity.Chill -> R.string.voiceprint_chill_sub
                                VoiceprintSensitivity.Normal -> R.string.voiceprint_normal_sub
                                VoiceprintSensitivity.Strict -> R.string.voiceprint_strict_sub
                            },
                        ),
                        modifier = Modifier.testTag("voiceprint-sensitivity-${sensitivity.name.lowercase()}"),
                    )
                }
            }
        }
        if (needEnroll) {
            Text(
                stringResource(R.string.voiceprint_need_enroll),
                style = com.jhsoft.jha.ui.theme.MikaType.Caption.copy(color = c.bad),
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        GroupLabel(stringResource(R.string.voiceprint_voices))
        GroupCard {
            if (state.profiles.isEmpty()) {
                ListRow(null, stringResource(R.string.voiceprint_none), first = true)
            } else {
                state.profiles.forEachIndexed { index, profile ->
                    ListRow(
                        MikaIcons.Mic, profile.name, first = index == 0,
                        modifier = Modifier.testTag("voiceprint-profile-${profile.id}"),
                    ) {
                        IconButton(onClick = { store.remove(profile.id) }) {
                            Icon(MikaIcons.Trash, contentDescription = stringResource(R.string.voiceprint_delete), tint = c.bad)
                        }
                    }
                }
            }
        }

        GroupLabel(stringResource(R.string.voiceprint_add))
        GroupCard(note = stringResource(R.string.voiceprint_add_sub)) {
            MikaTextField(
                name, { name = it },
                modifier = Modifier.fillMaxWidth().padding(12.dp).testTag("voiceprint-name"),
                singleLine = true,
                label = { Text(stringResource(R.string.voiceprint_name_hint)) },
            )
            listOf(R.string.voiceprint_phrase_1, R.string.voiceprint_phrase_2, R.string.voiceprint_phrase_3).forEachIndexed { index, phrase ->
                val recorded = utterances.size > index
                ListRow(
                    MikaIcons.Mic, stringResource(phrase), first = index == 0,
                    subtitle = if (recorded) stringResource(R.string.voiceprint_recorded) else null,
                    modifier = Modifier.testTag("voiceprint-phrase-$index"),
                ) {
                    if (recorded) RowValue("✓") else RowValue("${index + 1}/3")
                }
            }
            MikaButton(
                stringResource(if (recording) R.string.voiceprint_stop else R.string.voiceprint_record),
                { toggleRecord { pcm -> utterances.add(pcm) } },
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("voiceprint-record"),
                kind = ButtonKind.Secondary,
                enabled = modelReady,
            )
            MikaButton(
                stringResource(R.string.voiceprint_save),
                {
                    utterances.toList().let { clips ->
                        scope.launch {
                            withContext(Dispatchers.IO) { store.enroll(name, clips) }
                            name = ""
                            utterances.clear()
                            needEnroll = false
                        }
                    }
                },
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("voiceprint-save"),
                enabled = name.isNotBlank() && utterances.size >= 3 && !recording && modelReady,
            )
        }

        GroupLabel(stringResource(R.string.voiceprint_test))
        GroupCard(note = stringResource(R.string.voiceprint_test_sub)) {
            ListRow(null, stringResource(R.string.voiceprint_test), first = true, onClick = {
                if (!modelReady) return@ListRow
                toggleRecord { pcm ->
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            store.bestMatch(pcm)?.let { (profile, score) ->
                                tr(R.string.voiceprint_score, profile.name, (score * 100).toInt())
                            } ?: tr(R.string.voiceprint_not_recognized)
                        }
                        testResult = result
                    }
                }
            }, modifier = Modifier.testTag("voiceprint-test")) {
                RowValue(testResult ?: "")
            }
        }
        FooterNote(stringResource(R.string.voiceprint_note), Modifier.padding(top = 16.dp))
    }
}
