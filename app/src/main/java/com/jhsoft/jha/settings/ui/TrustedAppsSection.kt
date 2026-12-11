package com.jhsoft.jha.settings.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhsoft.jha.MikaApp
import com.jhsoft.jha.R
import com.jhsoft.jha.ui.components.ButtonKind
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.MikaButton
import com.jhsoft.jha.ui.components.MikaTextField
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaTheme

/**
 * 安全总管的可信 App 名单:填包名加进来后,在这些 App 里发送/提交不再逐次询问;
 * 付款、删除仍照常问。名单只存本机,删掉即恢复逐次询问。
 */
@Composable
internal fun TrustedAppsSection() {
    val context = LocalContext.current
    val store = remember { (context.applicationContext as MikaApp).approvals }
    val trusted by store.trustedApps.collectAsState()
    var pkg by remember { mutableStateOf("") }
    val c = MikaTheme.colors

    GroupLabel(stringResource(R.string.trusted_apps_title))
    GroupCard(note = stringResource(R.string.trusted_apps_sub)) {
        MikaTextField(
            pkg, { pkg = it },
            modifier = Modifier.fillMaxWidth().padding(12.dp).testTag("trusted-app-input"),
            singleLine = true,
            label = { Text(stringResource(R.string.trusted_apps_hint)) },
        )
        MikaButton(
            stringResource(R.string.trusted_apps_add),
            {
                store.setTrustedApp(pkg, true)
                pkg = ""
            },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("trusted-app-add"),
            kind = ButtonKind.Secondary,
            enabled = pkg.isNotBlank(),
        )
        if (trusted.isEmpty()) {
            ListRow(null, stringResource(R.string.trusted_apps_empty), first = true)
        } else {
            trusted.sorted().forEachIndexed { index, name ->
                ListRow(
                    MikaIcons.Check, name, first = index == 0,
                    modifier = Modifier.testTag("trusted-app-$name"),
                ) {
                    IconButton(onClick = { store.setTrustedApp(name, false) }) {
                        Icon(MikaIcons.Trash, contentDescription = stringResource(R.string.trusted_apps_delete), tint = c.bad)
                    }
                }
            }
        }
    }
}
