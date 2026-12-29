package com.jhsoft.jha.ui.launcher

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JuniorLauncherTest {
    private val apps = listOf(
        LauncherApp("WhatsApp", "com.whatsapp", "com.whatsapp.Main", LauncherCategory.Social, null),
        LauncherApp("Chrome", "com.android.chrome", "com.android.chrome.Main", LauncherCategory.AiDev, null),
        LauncherApp("YouTube", "com.google.android.youtube", "com.google.android.youtube.Main", LauncherCategory.Media, null),
        LauncherApp("Settings", "com.android.settings", "com.android.settings.Main", LauncherCategory.System, null),
    )

    @Test fun darkAndLightCommandsSwitchTheme() {
        assertEquals(LauncherPlan.SetTheme(true), planLauncherCommand("dark mode koro", apps, dark = false))
        assertEquals(LauncherPlan.SetTheme(false), planLauncherCommand("light mode", apps, dark = true))
    }

    @Test fun panelCommandsGoToHubAndApps() {
        assertEquals(LauncherPlan.GoPanel(0), planLauncherCommand("hub kholo", apps, dark = false))
        assertEquals(LauncherPlan.GoPanel(2), planLauncherCommand("সব অ্যাপ দেখাও", apps, dark = false))
        assertEquals(LauncherPlan.OpenShade, planLauncherCommand("notifications dekho", apps, dark = false))
    }

    @Test fun appNameOpensMatchingApp() {
        val plan = planLauncherCommand("WhatsApp kholo", apps, dark = false)
        assertTrue(plan is LauncherPlan.OpenApp)
        assertEquals("com.whatsapp", (plan as LauncherPlan.OpenApp).app.packageName)
    }

    @Test fun unknownCommandBecomesDraftForAgent() {
        assertEquals(
            LauncherPlan.OpenDraft("Rahim ke kalke 10 tay meeting er kotha bolo"),
            planLauncherCommand("Rahim ke kalke 10 tay meeting er kotha bolo", apps, dark = false),
        )
    }

    @Test fun blankCommandPlansNothing() {
        assertEquals(null, planLauncherCommand("  ", apps, dark = false))
    }

    @Test fun categoriesClassifyKnownPackages() {
        assertEquals(
            LauncherCategory.Social,
            classifyLauncherCategory("com.whatsapp", ApplicationInfo.CATEGORY_UNDEFINED, isSystem = false),
        )
        assertEquals(
            LauncherCategory.Media,
            classifyLauncherCategory("com.google.android.youtube", ApplicationInfo.CATEGORY_UNDEFINED, isSystem = false),
        )
        assertEquals(
            LauncherCategory.AiDev,
            classifyLauncherCategory("com.termux", ApplicationInfo.CATEGORY_UNDEFINED, isSystem = false),
        )
        assertEquals(
            LauncherCategory.System,
            classifyLauncherCategory("com.android.settings", ApplicationInfo.CATEGORY_UNDEFINED, isSystem = true),
        )
    }

    @Test fun geminiPlanParsesStepsAndReply() {
        val plan = parseGeminiPlan(
            """{"intent":"open_and_message","reply_bn":"ঠিক আছে","steps":[
                {"action":"set_expression","value":"thinking"},
                {"action":"switch_panel","target":"apps"},
                {"action":"fly_to_app","app_id":"whatsapp"},
                {"action":"execute_app","app_id":"whatsapp","payload":{"action":"send_message","text":"হ্যালো"}},
                {"action":"return_home"}
            ]}""",
        )
        assertEquals("ঠিক আছে", plan?.reply)
        assertEquals(5, plan?.steps?.size)
        assertEquals("switch_panel", plan?.steps?.get(1)?.action)
        assertEquals("apps", plan?.steps?.get(1)?.target)
        assertEquals("whatsapp", plan?.steps?.get(3)?.appId)
        assertEquals("হ্যালো", plan?.steps?.get(3)?.payloadText)
    }

    @Test fun greetingNeverOpensCameraApp() {
        val plan = planLauncherCommand("তুমি কেমন আছো?", apps, dark = false)
        assertTrue(plan is LauncherPlan.SpeakReply)
        assertTrue((plan as LauncherPlan.SpeakReply).text.contains("ভালো"))
    }

    @Test fun bareAppNameStillOpens() {
        val plan = planLauncherCommand("YouTube", apps, dark = false)
        assertTrue(plan is LauncherPlan.OpenApp)
    }

    @Test fun partialAppMentionNeedsOpenVerb() {
        val noVerb = planLauncherCommand("whatsapp-এ একটা ছবি আছে", apps, dark = false)
        assertTrue(noVerb is LauncherPlan.OpenDraft)
        val withVerb = planLauncherCommand("WhatsApp খোলো", apps, dark = false)
        assertTrue(withVerb is LauncherPlan.OpenApp)
    }

    @Test fun geminiPlanStripsFencesAndRejectsGarbage() {
        val fenced = parseGeminiPlan("```json\n{\"steps\":[{\"action\":\"return_home\"}]}\n```")
        assertEquals("return_home", fenced?.steps?.firstOrNull()?.action)
        assertEquals(null, parseGeminiPlan("not json at all"))
        assertEquals(null, parseGeminiPlan("""{"steps":[]}"""))
        assertEquals(null, parseGeminiPlan("""{"reply_bn":"hi"}"""))
    }
}
