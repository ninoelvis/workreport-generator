package com.workreport.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 副标题护栏（v2.2.0 beta11）。
 *
 * 这一轮把「副标题」全清了：
 *  - 顶栏（首页 / 引导页）整条去掉 —— 首页「填写周报」卡片里已经写清楚了；
 *  - 历史记录页的副标题**只保留计数** —— 搜索能力由搜索框自己说明；
 *  - 「我的」页去掉副标题 —— 下面每一项自己都写清楚了。
 *
 * 沙箱里看不到真机效果，只能靠静态扫描把「别把副标题加回来」钉死。
 */
class SubtitleGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    /** 取出某个文件里 AppTopBar(...) 这一处调用的参数表 */
    private fun appTopBarCall(rel: String): String {
        val src = read(rel)
        val i = src.indexOf("AppTopBar(")
        assertTrue("$rel 里必须有 AppTopBar 调用", i >= 0)
        val j = src.indexOf(")", i)
        return src.substring(i, j)
    }

    @Test
    fun `首页与引导页的顶栏都不传副标题`() {
        listOf("ui/home/HomeScreen.kt", "ui/intro/IntroScreen.kt").forEach { rel ->
            assertFalse(
                "$rel 的顶栏不许再传副标题",
                appTopBarCall(rel).contains("subtitle"),
            )
        }
    }

    @Test
    fun `历史记录页副标题只保留计数`() {
        val src = read("ui/history/HistoryScreen.kt")
        val m = Regex("\"共 \\\$\\{state\\.totalCount\\} 份([^\"]*)\"")
            .find(src)
        assertTrue("历史记录页要有「共 N 份」这个计数", m != null)
        assertTrue(
            "计数后面不许再夹带别的说明文字（搜索能力由搜索框自己说明）",
            m!!.groupValues[1].isBlank(),
        )
    }

    @Test
    fun `我的页没有副标题`() {
        val src = read("ui/profile/ProfileScreen.kt")
        assertFalse(
            "「我的」页去掉副标题（下面每一项自己都写清楚了）",
            src.contains("个人设置与快捷配置"),
        )
    }
}
