package com.workreport.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 顶栏版式护栏（v2.2.0 beta11）。
 *
 * 顶栏的「字标 + 标题」先后调了六版：
 *   14dp 贴边 → 标题靠右 → 左对齐 28dp/21sp → 基线对齐 + 竖线 → 上下分行 → 现在的**单行方案 1**。
 * 前五版都被判「不美观 / 不协调 / 对不齐」，所以把最终版式钉死：
 *
 *  - **单行**：WorkReport 字标 │ 工作报告生成器，三个元素共用同一条垂直中线；
 *  - **不许用基线对齐**：alignByBaseline 取的是图片底边，
 *    而字标 PNG 内部有透明留白，肉眼看字标永远比标题高一截 —— 真机上的「对不齐」；
 *  - 左右留白必须对称。
 */
class TopBarLayoutGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    /**
     * 只截出 AppTopBar 这个函数（参数表 + 函数体），避免误伤同文件里的其它组件。
     */
    private fun appTopBarSource(): String {
        val src = read("ui/common/Components.kt")
        val start = src.indexOf("fun AppTopBar(")
        assertTrue("Components.kt 里必须还有 AppTopBar", start >= 0)
        val end = src.indexOf("\n/**", start)
        return if (end > start) src.substring(start, end) else src.substring(start)
    }

    @Test
    fun `顶栏是单行：字标 竖线 标题依次排布`() {
        val src = appTopBarSource()
        val wordmark = src.indexOf("Wordmark(width = TOPBAR_WORDMARK_WIDTH)")
        val hairline = src.indexOf("VerticalHairline()")
        val title = src.indexOf("title,")
        assertTrue("顶栏里必须有字标", wordmark >= 0)
        assertTrue("顶栏里必须有那条细竖线", hairline >= 0)
        assertTrue("顶栏里必须有标题", title >= 0)
        assertTrue("顺序必须是 字标 → 竖线 → 标题", wordmark < hairline && hairline < title)
        assertTrue(
            "三个元素必须共用同一条垂直中线（视觉居中，不是基线对齐）",
            src.contains("verticalAlignment = Alignment.CenterVertically"),
        )
    }

    @Test
    fun `不许用基线对齐字标`() {
        val src = read("ui/common/Components.kt")
        assertFalse(
            "字标是带透明留白的图片，alignByBaseline 取的是图片底边，视觉上一定偏高（对不齐）",
            src.contains("alignByBaseline()"),
        )
    }

    @Test
    fun `顶栏左右留白必须对称`() {
        val src = read("ui/common/Components.kt")
        assertTrue(
            "左右留白要用同一个常量（对称才稳）",
            src.contains("TOPBAR_H_PADDING"),
        )
        assertTrue(
            "padding 必须同时用左右两个留白常量",
            src.contains("start = TOPBAR_H_PADDING, end = TOPBAR_H_PADDING"),
        )
    }

    @Test
    fun `顶栏不许再有副标题参数`() {
        val src = read("ui/common/Components.kt")
        val params = Regex("fun AppTopBar\\(([^)]*)\\)", RegexOption.DOT_MATCHES_ALL)
            .find(src)?.groupValues?.get(1) ?: ""
        assertFalse(
            "v2.2.0 beta11 起顶栏整条去掉副标题（首页「填写周报」卡片里已经写清楚了）",
            params.contains("subtitle"),
        )
    }
}
