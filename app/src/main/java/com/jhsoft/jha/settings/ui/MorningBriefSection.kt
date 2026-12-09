package com.jhsoft.jha.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.jhsoft.jha.R
import com.jhsoft.jha.task.MorningBrief
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.MikaDialog
import com.jhsoft.jha.ui.components.MikaSwitch
import com.jhsoft.jha.ui.components.RadioRow
import com.jhsoft.jha.ui.components.RowChevron
import com.jhsoft.jha.ui.components.RowValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 晨报时刻的现成选项;要别的时刻去计划页改那条计划即可。 */
private val BRIEF_PRESETS = listOf(6 to 0, 7 to 0, 7 to 30, 8 to 0, 9 to 0)

private fun briefClock(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

/** 「任务运行」里的晨报一组:开关 + 时刻。开关状态以本机偏好为准,排程在后台做(要写计划文件+闹钟)。 */
@Composable
internal fun MorningBriefSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(MorningBrief.state(context)) }
    var editing by remember { mutableStateOf(false) }

    fun update(enabled: Boolean, hour: Int, minute: Int) {
        state = MorningBrief.BriefState(enabled, hour, minute)
        scope.launch { withContext(Dispatchers.IO) { MorningBrief.apply(context, enabled, hour, minute) } }
    }

    GroupLabel(stringResource(R.string.morning_brief_title))
    GroupCard(note = stringResource(R.string.morning_brief_sub)) {
        ListRow(
            null, stringResource(R.string.morning_brief_title), first = true,
            onClick = { update(!state.enabled, state.hour, state.minute) },
        ) {
            MikaSwitch(state.enabled, { update(it, state.hour, state.minute) }, Modifier.testTag("morning-brief-switch"))
        }
        if (state.enabled) {
            ListRow(
                null, stringResource(R.string.morning_brief_time), onClick = { editing = true },
                modifier = Modifier.testTag("morning-brief-time"),
            ) {
                RowValue(briefClock(state.hour, state.minute))
                RowChevron()
            }
        }
    }
    if (editing) {
        MikaDialog(
            onDismissRequest = { editing = false },
            title = { Text(stringResource(R.string.morning_brief_time)) },
            text = {
                Column {
                    BRIEF_PRESETS.forEachIndexed { i, (h, m) ->
                        RadioRow(
                            briefClock(h, m), selected = state.hour == h && state.minute == m,
                            onClick = { update(true, h, m); editing = false }, first = i == 0,
                            modifier = Modifier.testTag("morning-brief-preset-$h-${m.toString().padStart(2, '0')}"),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { editing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
