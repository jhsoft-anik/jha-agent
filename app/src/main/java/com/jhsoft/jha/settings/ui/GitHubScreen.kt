package com.jhsoft.jha.settings.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.jhsoft.jha.MikaApp
import com.jhsoft.jha.R
import com.jhsoft.jha.settings.GitHubAccountStore
import com.jhsoft.jha.settings.GitHubVerifyError
import com.jhsoft.jha.settings.GitHubVerifyException
import com.jhsoft.jha.ui.components.ButtonKind
import com.jhsoft.jha.ui.components.FooterNote
import com.jhsoft.jha.ui.components.GroupCard
import com.jhsoft.jha.ui.components.GroupLabel
import com.jhsoft.jha.ui.components.ListRow
import com.jhsoft.jha.ui.components.MikaButton
import com.jhsoft.jha.ui.components.MikaTextField
import com.jhsoft.jha.ui.components.PageScaffold
import com.jhsoft.jha.ui.components.RowValue
import com.jhsoft.jha.ui.theme.MikaIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 设置 › 高级 › GitHub:贴一个 Personal Access Token 连上账号,当场用 GET /user 验。
 * 连上后后台任务的沙箱 shell 自动带 GH_TOKEN,git/curl/GitHub API 都能直接使;
 * 令牌加密存本机,断开即清。界面上不回显令牌。
 */
@Composable
fun GitHubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { (context.applicationContext as MikaApp).githubAccount }
    val account by store.state.collectAsState()
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<GitHubVerifyError?>(null) }

    fun connect() {
        val value = token.trim()
        if (value.isEmpty() || busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val user = store.verify(value)
                store.save(value, user)
                token = ""
                // 连上就把 gh 下好装进沙箱(后台,不挡界面);已经装过/正在下就跳过。
                com.jhsoft.jha.cap.sandbox.GhInstaller.ensureAsync(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GitHubVerifyException) {
                error = e.kind
            } catch (_: Exception) {
                error = GitHubVerifyError.Network
            } finally {
                busy = false
            }
        }
    }

    PageScaffold(stringResource(R.string.github_title), onBack) {
        GroupLabel(stringResource(R.string.github_title))
        if (account.connected) {
            GroupCard {
                ListRow(
                    MikaIcons.Code, "@${account.login}", account.name, first = true,
                    modifier = Modifier.testTag("github-account"),
                ) { RowValue(stringResource(R.string.github_connected)) }
            }
            // gh CLI 状态:装好了不出按钮;没装/失败时给一个手动下载(打开过 App 也会自动下)。
            val ghProgress by com.jhsoft.jha.cap.sandbox.GhInstaller.progress(context).collectAsState()
            val ghInstalled = com.jhsoft.jha.cap.sandbox.GhInstaller.installed(context) ||
                ghProgress.phase == com.jhsoft.jha.about.DownloadPhase.Ready
            GroupCard {
                ListRow(
                    MikaIcons.Code,
                    stringResource(R.string.gh_cli_status),
                    subtitle = when {
                        ghInstalled -> stringResource(R.string.gh_cli_installed)
                        ghProgress.phase == com.jhsoft.jha.about.DownloadPhase.Downloading && ghProgress.totalBytes > 0 ->
                            stringResource(
                                R.string.about_update_progress,
                                (ghProgress.doneBytes * 100 / ghProgress.totalBytes).toInt(),
                            )
                        ghProgress.phase == com.jhsoft.jha.about.DownloadPhase.Failed ->
                            stringResource(R.string.voiceprint_model_failed)
                        else -> null
                    },
                    modifier = Modifier.testTag("github-cli-row"),
                ) {
                    if (!ghInstalled && ghProgress.phase != com.jhsoft.jha.about.DownloadPhase.Downloading) {
                        MikaButton(
                            stringResource(R.string.gh_cli_download),
                            { com.jhsoft.jha.cap.sandbox.GhInstaller.ensureAsync(context) },
                            Modifier.testTag("github-cli-download"),
                            kind = ButtonKind.Secondary,
                        )
                    }
                }
            }
            MikaButton(
                stringResource(R.string.github_disconnect),
                { store.clear() },
                Modifier.fillMaxWidth().padding(top = 12.dp).testTag("github-disconnect"),
                kind = ButtonKind.Secondary,
            )
        } else {
            GroupCard {
                MikaTextField(
                    token, { token = it; error = null },
                    modifier = Modifier.fillMaxWidth().padding(12.dp).testTag("github-token"),
                    singleLine = true,
                    label = { Text(stringResource(R.string.github_token_label)) },
                    placeholder = { Text(stringResource(R.string.github_token_hint)) },
                    supportingText = {
                        Text(
                            stringResource(
                                when (error) {
                                    GitHubVerifyError.BadToken -> R.string.github_error_bad_token
                                    GitHubVerifyError.Network -> R.string.github_error_network
                                    GitHubVerifyError.Unexpected -> R.string.github_error_unexpected
                                    null -> R.string.github_token_sub
                                },
                            ),
                        )
                    },
                    isError = error != null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }
            MikaButton(
                stringResource(if (busy) R.string.github_checking else R.string.github_connect),
                ::connect,
                Modifier.fillMaxWidth().padding(top = 12.dp).testTag("github-connect"),
                enabled = token.isNotBlank() && !busy,
            )
            MikaButton(
                stringResource(R.string.github_create_token),
                {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens/new?description=JHA&scopes=repo")),
                    )
                },
                Modifier.fillMaxWidth().padding(top = 8.dp).testTag("github-create-token"),
                kind = ButtonKind.Tonal,
            )
        }
        FooterNote(stringResource(R.string.github_note), Modifier.padding(top = 16.dp))
    }
}
