package com.jhsoft.jha.task

import android.content.Context
import com.jhsoft.jha.chat.ConversationStore
import com.jhsoft.jha.core.trigger.TriggerDefinition
import com.jhsoft.jha.core.trigger.TriggerSource
import com.jhsoft.jha.i18n.AppLanguage
import com.jhsoft.jha.settings.ChatLanguage
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/**
 * 本月支出小结:设置里点一次,就在新对话里跑一趟任务——翻看短信里本月的交易(银行/卡/bKash/Nagad 等),
 * 把金额理出来算合计、按类汇总,结果发回那个对话(带通知)。只读不发:不回任何短信、不打开银行 App。
 */
object ExpenseTracker {

    /** 返回新对话 id;结果到了会通知,点通知就进那个对话。必须在后台线程调(要排闹钟+写计划)。 */
    fun start(context: Context): String {
        val app = context.applicationContext
        val threadId = ConversationStore.shared(app).newConversation()
        val plan = TriggerDefinition(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            goal = goal(app),
            nextAtMs = System.currentTimeMillis(),
            source = TriggerSource.User,
        )
        TriggerRuntime.schedule(app, plan)
        return threadId
    }

    internal fun goal(context: Context): String {
        val language = ChatLanguage.explicitDisplayName(context)
            ?: Locale.forLanguageTag(AppLanguage.resolved(context).tag ?: "en").getDisplayLanguage(Locale.ENGLISH)
        val month = LocalDate.now().let { "%04d-%02d".format(it.year, it.monthValue) }
        return """
            |Summarise this month's spending ($month). Reply in $language.
            |1. Open the Messages app on the background screen and go through this month's SMS from money senders (banks, cards, bKash, Nagad, Rocket and similar). Scroll/search as needed; only count transactions dated in $month.
            |2. For each, note date, sender, type (payment / cash-out / send money / received / fee) and amount in taka. Ignore marketing and balance-only notices with no transaction amount. If the same transaction appears twice (e.g. two SMS for one payment), count it once.
            |3. Use the sandbox Python to total spending (money out) vs money in, and break spending down by sender/category. Show a small chart if it helps.
            |4. Reply with: total spent, total received, the biggest categories, and the 5 largest single expenses. List anything you could not read honestly instead of guessing.
            |Strictly read-only: do not reply to any SMS, do not open banking apps, do not move any money.
        """.trimMargin()
    }
}
