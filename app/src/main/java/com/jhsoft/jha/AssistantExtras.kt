package com.jhsoft.jha

import android.content.Context
import com.jhsoft.jha.settings.GitHubAccountStore

/**
 * 给聊天与后台任务提示词加的本机事实:用户可能用 Banglish(罗马字母孟加拉语)或孟加拉语脚本说话,两种都要懂;
 * GitHub 连上后在沙箱 shell 里 gh + GH_TOKEN 都可用,GitHub 问题要真去查、不能凭空答。
 * 没接 GitHub 时只留语言那句。
 */
object AssistantExtras {
    fun text(context: Context): String {
        val parts = mutableListOf(
            "The user may write in Banglish (Bengali written in Latin letters) or in Bangla script: understand both naturally.",
        )
        val gh = GitHubAccountStore.get(context.applicationContext).state.value
        if (gh.connected) {
            parts += "GitHub is connected as @${gh.login}. For GitHub questions (repositories, issues, releases), " +
                "use the sandbox shell: gh is installed there and GH_TOKEN/GITHUB_TOKEN are in the environment. " +
                "Answer from gh output (e.g. `gh repo list`), never guess counts or names."
        }
        return parts.joinToString("\n\n", prefix = "\n\n")
    }
}
