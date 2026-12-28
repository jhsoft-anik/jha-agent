package com.jhsoft.jha.task

import android.content.Context
import com.jhsoft.jha.chat.ConversationStore
import com.jhsoft.jha.core.trigger.Scheduled
import com.jhsoft.jha.core.trigger.TriggerDefinition
import com.jhsoft.jha.core.trigger.TriggerSource
import com.jhsoft.jha.core.trigger.nextCalendarAt
import com.jhsoft.jha.i18n.AppLanguage
import com.jhsoft.jha.settings.ChatLanguage
import java.time.ZoneId
import java.util.Locale

/**
 * 每日晨报:设置里开一次,就在选定的钟点每天跑一条简报任务(天气、头条、日程、没读的 WhatsApp),
 * 结果发到它自己那个对话里。开关和时间存在本机偏好里;关掉就删计划。
 */
object MorningBrief {
    const val TRIGGER_ID = "morning-brief"

    private const val PREFS = "morning-brief"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_THREAD = "threadId"

    data class BriefState(val enabled: Boolean = false, val hour: Int = 7, val minute: Int = 30)

    fun state(context: Context): BriefState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return BriefState(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            hour = prefs.getInt(KEY_HOUR, 7).coerceIn(0, 23),
            minute = prefs.getInt(KEY_MINUTE, 30).coerceIn(0, 59),
        )
    }

    /**
     * 开/关/改时间后生效:开就把计划(每天同一钟点)排上,关就删掉。返回排程结果;
     * 没开精确闹钟权限时 [Scheduled] 如实说未提示,界面可据此引导。
     */
    @Synchronized
    fun apply(context: Context, enabled: Boolean, hour: Int, minute: Int): Scheduled? {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        if (!enabled) {
            prefs.edit().putBoolean(KEY_ENABLED, false).apply()
            TriggerRuntime.remove(app, TRIGGER_ID)
            return null
        }
        val threadId = prefs.getString(KEY_THREAD, null) ?: ConversationStore.shared(app).newConversation()
            .also { prefs.edit().putString(KEY_THREAD, it).apply() }
        val zone = ZoneId.systemDefault().id
        val clock = "%02d:%02d".format(h, m)
        val definition = TriggerDefinition(
            id = TRIGGER_ID,
            threadId = threadId,
            goal = goal(app),
            nextAtMs = nextCalendarAt(clock, zone, emptyList(), System.currentTimeMillis()),
            calendarTime = clock,
            calendarZone = zone,
            calendarDays = emptyList(),
            source = TriggerSource.User,
        )
        prefs.edit()
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_HOUR, h)
            .putInt(KEY_MINUTE, m)
            .apply()
        return TriggerRuntime.schedule(app, definition)
    }

    /** 简报要做的事;语言跟着聊天语言走(没单独选聊天语言就跟界面语言)。 */
    internal fun goal(context: Context): String {
        val language = ChatLanguage.explicitDisplayName(context)
            ?: Locale.forLanguageTag((AppLanguage.resolved(context).tag ?: "en")).getDisplayLanguage(Locale.ENGLISH)
        return """
            |Prepare today's morning brief, in a few short sections. Reply in $language.
            |1. Weather today for the user's city (find it from memory/context; default to Dhaka if unknown): conditions, high/low, rain chance. One or two lines.
            |2. Top headlines: 3-5, mixing Bangladesh news (in Bangla if the reply language is Bangla) and world news, each with its source.
            |3. Today's calendar events, if a calendar is reachable; if not, skip this section silently.
            |4. Unread WhatsApp chats: open WhatsApp, look at the chat list, and summarise each unread chat in one line (who, what they seem to want). Do NOT reply to anyone. If WhatsApp cannot be opened or is locked, write one line saying so and continue.
            |Keep it short and scannable. This is a briefing, not a conversation.
        """.trimMargin()
    }
}
