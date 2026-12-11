package com.jhsoft.jha.settings.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhsoft.jha.R
import com.jhsoft.jha.chat.ConversationStore
import com.jhsoft.jha.core.trigger.TriggerDefinition
import com.jhsoft.jha.core.trigger.TriggerSource
import com.jhsoft.jha.proactive.ListenerComponent
import com.jhsoft.jha.task.TriggerRuntime
import com.jhsoft.jha.ui.components.ButtonKind
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.MikaButton
import com.jhsoft.jha.ui.components.MikaTextField
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * 「任务运行」里的通知触发计划:选一个 App(包名)+ 可选包含词,通知一到就跑填写的任务。
 * 需要在系统设置里给 JHA 通知使用权;保存时顺手启用监听组件(不自动开权限,权限页要用户自己在系统里开)。
 */
@Composable
internal fun NotificationTriggersSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = MikaTheme.colors
    var pkg by remember { mutableStateOf("") }
    var contains by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var triggers by remember { mutableStateOf<List<TriggerDefinition>>(emptyList()) }

    LaunchedEffect(refresh) {
        triggers = withContext(Dispatchers.IO) {
            TriggerRuntime.list(context).filter { it.notifyApp != null }
        }
    }

    fun reload() { refresh++ }

    GroupLabel(stringResource(R.string.notify_triggers_title))
    GroupCard(note = stringResource(R.string.notify_triggers_sub)) {
        MikaTextField(
            pkg, { pkg = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("notify-trigger-pkg"),
            singleLine = true,
            label = { Text(stringResource(R.string.notify_app_hint)) },
        )
        MikaTextField(
            contains, { contains = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("notify-trigger-contains"),
            singleLine = true,
            label = { Text(stringResource(R.string.notify_contains_hint)) },
        )
        MikaTextField(
            goal, { goal = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("notify-trigger-goal"),
            label = { Text(stringResource(R.string.notify_goal_hint)) },
        )
        MikaButton(
            stringResource(R.string.notify_add),
            {
                val appPkg = pkg.trim()
                val goalText = goal.trim()
                scope.launch {
                    withContext(Dispatchers.IO) {
                        val threadId = ConversationStore.shared(context).newConversation()
                        TriggerRuntime.schedule(
                            context,
                            TriggerDefinition(
                                id = UUID.randomUUID().toString(),
                                threadId = threadId,
                                goal = goalText,
                                nextAtMs = Long.MAX_VALUE,
                                notifyApp = appPkg,
                                notifyContains = contains.trim().ifBlank { null },
                                source = TriggerSource.User,
                            ),
                        )
                        ListenerComponent.enable(context)
                    }
                    pkg = ""
                    contains = ""
                    goal = ""
                    reload()
                }
            },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("notify-trigger-add"),
            kind = ButtonKind.Secondary,
            enabled = pkg.isNotBlank() && goal.isNotBlank(),
        )
        MikaButton(
            stringResource(R.string.notify_open_settings),
            {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("notify-trigger-settings"),
            kind = ButtonKind.Tonal,
        )
        if (triggers.isEmpty()) {
            ListRow(null, stringResource(R.string.notify_empty), first = true)
        } else {
            triggers.forEachIndexed { index, trigger ->
                ListRow(
                    MikaIcons.Bell, trigger.goal.take(60), trigger.notifyApp, first = index == 0,
                    modifier = Modifier.testTag("notify-trigger-${trigger.id}"),
                ) {
                    IconButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { TriggerRuntime.remove(context, trigger.id) }
                            reload()
                        }
                    }) {
                        Icon(MikaIcons.Trash, contentDescription = stringResource(R.string.trusted_apps_delete), tint = c.bad)
                    }
                }
            }
        }
    }
}
