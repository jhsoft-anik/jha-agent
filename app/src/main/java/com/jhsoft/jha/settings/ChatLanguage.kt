package com.jhsoft.jha.settings

import android.content.Context
import com.jhsoft.jha.i18n.AppLanguage
import java.util.Locale

/**
 * 聊天回复用哪种语言:聊天设置里单独选的语言;没选(或选了「跟 App 一样」)就跟着 App 界面语言。
 * 选了就把「用这种语言回复」写进聊天助手的系统提示词,下一条回复起生效。
 */
object ChatLanguage {
    /** 明确选了聊天语言才返回它(英文名,给提示词用);没选为 null,表示不加这条指令(模型跟界面语言走)。 */
    fun explicitDisplayName(context: Context): String? =
        explicit(context)?.let { Locale.forLanguageTag(it.tag!!).getDisplayLanguage(Locale.ENGLISH) }
            ?.takeIf(String::isNotBlank)

    /** 选定的聊天语言(界面语言兜底),给标题生成这类只需要一个标签的地方用。 */
    fun resolved(context: Context): AppLanguage = explicit(context) ?: AppLanguage.resolved(context)

    private fun explicit(context: Context): AppLanguage? =
        VoiceSettings.get(context).state.value.chatLanguage?.let(AppLanguage::fromTag)?.takeIf { it.tag != null }
}
