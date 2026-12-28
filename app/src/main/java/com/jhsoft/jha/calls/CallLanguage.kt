package com.jhsoft.jha.calls

import android.content.Context
import com.jhsoft.jha.i18n.AppLanguage
import com.jhsoft.jha.settings.VoiceSettings

/**
 * 这通电话用哪种语言:设置里单独选的通话语言;没选就跟着 App 界面语言。
 * 和界面语言分开,界面用英文也能用孟加拉语打电话。
 */
object CallLanguage {
    fun resolved(context: Context): AppLanguage =
        VoiceSettings.get(context).state.value.callLanguage?.let(AppLanguage::fromTag)
            ?: AppLanguage.resolved(context)

    /** 资源、摘要和问候语用的标签,如 `bn`。 */
    fun tag(context: Context): String = resolved(context).tag ?: AppLanguage.English.tag!!

    /** 识别和朗读用的完整标签,如 `bn-BD`。 */
    fun speechTag(context: Context): String = resolved(context).speechTag ?: AppLanguage.English.speechTag!!
}
