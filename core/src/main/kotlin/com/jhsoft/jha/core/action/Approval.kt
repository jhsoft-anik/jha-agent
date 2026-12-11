package com.jhsoft.jha.core.action

import com.jhsoft.jha.core.safety.gate.ConfirmationRequest
import com.jhsoft.jha.core.run.Attendance
import com.jhsoft.jha.core.run.RunOrigin
import com.jhsoft.jha.core.run.RunProvenance

/**
 * 一个动作的风险等级(记进审批记录,核查据此知道任务做过对外的事)。[Read] 只看或只在界面间移动;[Change] 在界面上改东西(点、打字);
 * [External] 把东西交给别人(发送、提交);[Irreversible] 做了收不回(付款、下单、删除);[Unknown] 看不清点的是什么。
 */
enum class ActionRisk { Read, Change, External, Irreversible, Unknown;

    /** 会影响屏幕之外的世界(或拿不准会不会)。 */
    val outward: Boolean get() = this == External || this == Irreversible || this == Unknown
}

/**
 * [payment] 为 true 时这一步要花钱(付款、下单,或屏上有应付金额时的对外动作):询问时先问用户。
 * [ask] 不为空时是不在屏上、改了收不回的一步(工具按这次的参数声明),询问时也先问用户,
 * 给用户看的就是它;同意只放行一字不差的这一步。
 */
data class Risk(val level: ActionRisk, val payment: Boolean = false, val ask: ConfirmationRequest? = null)

/** 用户在确认卡片上的选择:同意这一次,或不同意。 */
enum class ConfirmChoice { Once, Deny;

    val approved: Boolean get() = this != Deny
}

/** 询问 / 自主:此刻是不是自主模式(中途换成自主时,正在跑的任务从下一步起照它)。由设置提供,测试里换成固定值。 */
fun interface ApprovalSettings {
    /** 自主模式:连付款也不先问。 */
    fun autonomous(): Boolean

    /** 安全总管:这个包名的 App 已被用户标为可信——在里面发送/提交不再逐次询问(付款、删除仍问)。 */
    fun trustedOutward(pkg: String?): Boolean = false

    companion object {
        /** 询问(默认):付款、工具声明要问的那几步(见 [Risk.ask])和一切对外/不可逆的动作都先问。 */
        val ASK = ApprovalSettings { false }
    }
}

sealed interface Approval {
    /** 不用问。 */
    data object Allow : Approval
    /** 要用户这一次的同意(有一次性同意就核对并用掉它)。 */
    data object Ask : Approval
    /** 本次运行不能向用户要同意，动作必须停下。 */
    data object Deny : Approval
}

/**
 * 审批判定:纯函数。JHA 的契约比上游严:付款、工具声明要问的(见 [Risk.ask]),以及一切对外
 * ([ActionRisk.External])、不可逆([ActionRisk.Irreversible])和拿不准([ActionRisk.Unknown])的动作,
 * 都要用户先同意。问不到人(无人值守、子任务)或不在手机上(渠道、定时、MCP 发起的)时,这些一律不做;
 * 只读和在界面上改动照做。
 */
object ApprovalPolicy {
    fun decide(risk: Risk, run: RunProvenance = RunProvenance()): Approval {
        val needsConsent = risk.payment || risk.ask != null || risk.level.outward
        if (!needsConsent) return Approval.Allow
        val cannotAsk = run.attendance == Attendance.Unattended || run.origin != RunOrigin.Ui
        return if (cannotAsk) Approval.Deny else Approval.Ask
    }
}
