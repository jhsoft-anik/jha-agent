package com.jhsoft.jha.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun comparesNumericParts() {
        assertTrue(AppVersion.isNewer("0.2.0", "0.1.0"))
        assertTrue(AppVersion.isNewer("0.10.0", "0.9.9"))
        assertTrue(AppVersion.isNewer("1.0", "0.99.99"))
        assertFalse(AppVersion.isNewer("0.1.0", "0.1.0"))
        assertFalse(AppVersion.isNewer("0.1.0", "0.2.0"))
    }

    @Test
    fun ignoresLeadingVAndMissingParts() {
        assertEquals(0, AppVersion.compare("v0.2.0", "0.2.0"))
        assertEquals(0, AppVersion.compare("V1.2", "1.2.0"))
        assertTrue(AppVersion.isNewer("v0.1.1", "0.1"))
        assertEquals("0.2.0", AppVersion.normalize(" v0.2.0 "))
    }

    @Test
    fun releaseBeatsPrerelease() {
        assertTrue(AppVersion.isNewer("0.2.0", "0.2.0-beta.1"))
        assertFalse(AppVersion.isNewer("0.2.0-beta.1", "0.2.0"))
        assertTrue(AppVersion.isNewer("0.2.0-beta.1", "0.1.0"))
        assertTrue(AppVersion.isNewer("0.2.0-beta.2", "0.2.0-beta.1"))
        assertTrue(AppVersion.isNewer("0.2.0-beta.10", "0.2.0-beta.9"))
        assertTrue(AppVersion.isNewer("0.2.0-rc.1", "0.2.0-beta.3"))
        assertTrue(AppVersion.isNewer("0.2.0-beta.1", "0.2.0-beta"))
    }

    @Test
    fun ciBuildTagsCompareByNumber() {
        // 发布标签 build-<CI 序号> 对已装的 <版本>-build.<序号>:大一号才是更新,同号不重复提示。
        assertTrue(AppVersion.isNewer("build-36", "0.5.0-build.35"))
        assertFalse(AppVersion.isNewer("build-35", "0.5.0-build.35"))
        assertFalse(AppVersion.isNewer("build-34", "0.5.0-build.35"))
        assertEquals(0, AppVersion.compare("build-35", "0.5.0-build.35"))
        // 还没带构建序号的本地版本(0.5.0)也认晚出的 CI 包为更新。
        assertTrue(AppVersion.isNewer("build-35", "0.5.0"))
        assertTrue(AppVersion.isNewer("build-35", "0.4.0"))
        // 双向一致:已装的是标签形式、候选是版本名时同理。
        assertTrue(AppVersion.isNewer("0.5.0-build.36", "build-35"))
        assertFalse(AppVersion.isNewer("0.5.0-build.35", "build-35"))
    }

    @Test
    fun buildMetadataIgnored() {
        assertEquals(0, AppVersion.compare("0.2.0+65fcf92", "0.2.0"))
    }
}
