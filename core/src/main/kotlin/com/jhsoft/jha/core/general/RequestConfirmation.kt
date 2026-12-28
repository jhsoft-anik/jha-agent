package com.jhsoft.jha.core.general

import com.jhsoft.jha.core.safety.gate.ConfirmationRequest
import com.jhsoft.jha.core.safety.gate.IrrevAction
import com.jhsoft.jha.core.safety.gate.IrreversibleDetector
import com.jhsoft.jha.core.prompt.Prompts
import com.jhsoft.jha.core.tool.ArgError
import com.jhsoft.jha.core.tool.Args
import com.jhsoft.jha.core.tool.CONFIRM_ACTIONS
import com.jhsoft.jha.core.tool.CONFIRM_FIELD_MAX
import com.jhsoft.jha.core.tool.HINT_PAYMENT_TAKEOVER
import com.jhsoft.jha.core.tool.Outcome
import com.jhsoft.jha.core.tool.Risk
import com.jhsoft.jha.core.tool.ToolContext
import com.jhsoft.jha.core.tool.ToolDef
import com.jhsoft.jha.core.tool.ToolExecution
import com.jhsoft.jha.core.tool.Verb
import com.jhsoft.jha.core.tool.capField
import com.jhsoft.jha.core.tool.fail
import com.jhsoft.jha.core.tool.okObj
import com.jhsoft.jha.core.tool.str
import kotlinx.serialization.json.put
import com.jhsoft.jha.core.screen.uistate.confirmTarget
import com.jhsoft.jha.core.screen.uistate.focus
import com.jhsoft.jha.core.screen.uistate.lastSnapshot
import com.jhsoft.jha.core.screen.uistate.session

/**
 * 对外或收不回的敏感一步(发送、提交、删除、下单等)前请用户同意;付款本身不在这里,交给用户亲手付。
 * 申报的前台核对用此刻重新读的一屏(不登记编号,不动模型手里的 ref)。
 */
internal object RequestConfirmation : SurfaceAware {
    override val verb = Verb.RequestConfirmation
    override val label = "请你同意"
    override val risk = Risk.Read
    override val def = ToolDef("request_confirmation",
        Prompts.tool("request_confirmation"),
        mapOf(
            "action" to str("Kind of action that needs the user's approval: send, delete, order, submit, or other.", CONFIRM_ACTIONS),
            "target" to str("Who or what the action is about (recipient, item, record), as shown on screen. At most $CONFIRM_FIELD_MAX characters."),
            "content" to str("What will be sent, submitted, deleted or bought: exact text, item, spec, quantity. At most $CONFIRM_FIELD_MAX characters."),
            "amount" to str("Amount and currency shown on screen when this action spends money; leave it out when it does not."),
            "app" to str(APP_NOTE),
        ), listOf("action", "target", "content", "app"))

    /** app 参数写什么按本任务的屏说:一块屏时写那块的写法,几块屏时各写一句。 */
    override fun def(ctx: ToolContext): ToolDef {
        val base = super.def(ctx)
        val surfaces = ctx.focus.surfaces
        val how = if (surfaces.size == 1) surfaces.single().targetNote
        else surfaces.joinToString("; ") { "on the ${it.id} screen, ${it.targetNote}" }
        return ToolDef(base.name, base.description, base.props + ("app" to str("$APP_NOTE: $how.")), base.required)
    }

    private const val APP_NOTE = "Where the action happens, as on screen now"

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        checkSurface(a, ctx)
        val action = a.str("action")!!.trim()
        val kind = IrrevAction.entries.firstOrNull { it.name == action }
            ?: throw ArgError("action", "must be one of ${CONFIRM_ACTIONS.joinToString("|")}")
        if (kind == IrrevAction.pay) {
            ctx.refusedPay = ConfirmationRequest(kind, capField(a.str("target", max = 10000)!!), capField(a.str("content", max = 10000)!!),
                a.str("amount", max = 10000)?.let(::capField), a.str("app")!!.trim())
            return fail("payment_requires_takeover", HINT_PAYMENT_TAKEOVER)
        }
        // 金额可选:发送一类不花钱的步骤不用写;下单,以及屏上有应付金额时的提交/删除,要写清金额
        val amount = a.str("amount", max = 10000)?.trim()?.takeIf { it.isNotEmpty() }
        val screen = ctx.session.peek()
        val amountRequired = kind == IrrevAction.order ||
            (kind in setOf(IrrevAction.submit, IrrevAction.delete) && screen?.let(IrreversibleDetector::hasPayableAmount) == true)
        if (amountRequired && amount?.any(Char::isDigit) != true) throw ArgError("amount",
            "required: the total the user will pay, as shown on screen")
        if (amount != null && amount.none(Char::isDigit)) throw ArgError("amount",
            "must be the amount shown on screen, or left out when this action spends no money")
        val app = ctx.confirmTarget(a.str("app")!!.trim())
        val req = ConfirmationRequest(
            kind, capField(a.str("target", max = 10000)!!), capField(a.str("content", max = 10000)!!),
            amount?.let(::capField), app,
        )
        val fg = screen?.packageName ?: ctx.lastSnapshot?.packageName
        return ToolExecution(okObj { put("asked", true) }, outcome = Outcome.Confirm(req, fg))
    }
}
