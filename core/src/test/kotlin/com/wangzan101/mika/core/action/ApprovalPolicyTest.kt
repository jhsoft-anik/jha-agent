package com.wangzan101.mika.core.action

import com.wangzan101.mika.core.run.Attendance
import com.wangzan101.mika.core.run.RunOrigin
import com.wangzan101.mika.core.run.RunProvenance
import org.junit.Assert.assertEquals
import org.junit.Test

class ApprovalPolicyTest {
    @Test fun outwardAsks() {
        for (level in ActionRisk.entries) {
            // JHA:对外、不可逆、拿不准的都要问;只读和界面改动不问
            val expected = if (level.outward) Approval.Ask else Approval.Allow
            assertEquals("$level", expected, ApprovalPolicy.decide(Risk(level)))
            assertEquals("$level payment", Approval.Ask, ApprovalPolicy.decide(Risk(level, payment = true)))
        }
    }

    @Test fun everyOriginAndAttendance() {
        for (origin in RunOrigin.entries) for (attendance in Attendance.entries) for (level in ActionRisk.entries) {
            val run = RunProvenance(origin, attendance)
            val unattended = origin != RunOrigin.Ui || attendance == Attendance.Unattended
            // 不花钱的:只读、改动谁发起都做;对外/不可逆/拿不准的在无人值守或不在手机上不做,否则先问
            val noMoney = when {
                !level.outward -> Approval.Allow
                unattended -> Approval.Deny
                else -> Approval.Ask
            }
            assertEquals("$origin $attendance $level", noMoney, ApprovalPolicy.decide(Risk(level), run))
            // 花钱的:只有手机上发起、人在场时问;问不到的(渠道、定时、MCP、子任务、无人值守)不做
            val expected = if (unattended) Approval.Deny else Approval.Ask
            assertEquals("$origin $attendance $level payment", expected, ApprovalPolicy.decide(Risk(level, payment = true), run))
        }
    }
}
