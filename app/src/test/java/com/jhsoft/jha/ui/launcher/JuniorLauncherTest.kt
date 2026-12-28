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
}
