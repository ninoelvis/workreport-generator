package com.workreport.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 日历月视图的**版式护栏**（v2.2.0 beta3）。
 *
 * 真实事故（beta3 真机）：日历打开是**一片空白**，一个格子都看不见。
 *
 * 根因：三个「固定宽度」的月份排进了一个 [Row] 里 ——
 * Row 会把可用宽度按顺序分给子控件，第一个月份把整行宽度吃光，
 * 后面两个被压成 0 宽（单元格里连文字都放不下）；
 * 而整行又要向左平移一页，于是第一个月份正好被推出屏幕，
 * 结果整页全白。
 *
 * 正确的做法：三个月份用 [Box] 叠放，各自填满容器宽度（宽度有界），
 * 再用 graphicsLayer 平移到各自的位置。
 *
 * 这里用静态扫描把这条守住 —— 沙箱里没有模拟器，
 * 交互与版式问题只能靠「代码不许写错」来防。
 */
class CalendarLayoutGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    @Test
    fun `月视图的三个月份不能排进固定宽度的Row`() {
        val src = read("ui/home/WeekCalendarSheet.kt")
        assertFalse(
            "不能给月份页设固定宽度：Row 会把宽度先给第一个，后面的页被压成 0 宽（整页空白）",
            src.contains(".width(pageWidthDp)"),
        )
        assertTrue(
            "月份页应叠放在同一个容器里，用平移来切换",
            src.contains("graphicsLayer { translationX = -pageWidth + offset }") &&
                src.contains("graphicsLayer { translationX = offset }") &&
                src.contains("graphicsLayer { translationX = pageWidth + offset }"),
        )
        assertTrue(
            "月份页应填满容器宽度（宽度有界，不会被挤扁）",
            src.contains(".fillMaxWidth()"),
        )
    }

    @Test
    fun `月份标题必须用数字而不是英文枚举`() {
        val src = read("ui/home/WeekCalendarSheet.kt")
        assertTrue(
            "月份标题要用 monthValue（m.month 是 Month 枚举，会显示成 SEPTEMBER）",
            src.contains("monthValue"),
        )
        assertFalse(
            "不要把 Month 枚举直接拼进标题",
            src.contains("{m.month}月"),
        )
    }


    @Test
    fun `整周高亮必须是整行一条连续胶囊，不能分段拼接`() {
        val src = read("ui/home/WeekCalendarSheet.kt")
        assertFalse(
            "不能再按格子分段画色带（分段拼出来的色块看着像两层东西叠在一起）",
            src.contains("enum class Band"),
        )
        assertFalse(
            "色带要用圆角矩形，不要用直角矩形分段拼",
            src.contains("drawRect("),
        )
        assertTrue(
            "整周高亮应画成一个连续圆角胶囊",
            src.contains("drawRoundRect("),
        )
        assertTrue(
            "每一行就是一个完整的周，整行高亮",
            src.contains("cells[row * CalendarMonth.COLS].date == selectedSunday"),
        )
    }

    @Test
    fun `点击反馈必须是圆形，不能用矩形涟漪压在色带上`() {
        val src = read("ui/home/WeekCalendarSheet.kt")
        assertTrue(
            "点击区域应是圆形数字，涟漪才是圆的",
            src.contains(".clip(CircleShape)"),
        )
        assertTrue(
            "圆形数字的点击热区",
            src.contains(".size(NUMBER_SIZE)"),
        )
    }

    @Test
    fun `每格高度与月视图总高必须成比例`() {
        val src = read("ui/home/WeekCalendarSheet.kt")
        assertTrue(
            "月视图容器的高度要按行数算出来，不能写死一个和格子对不上的数字",
            src.contains("GRID_HEIGHT = CELL_HEIGHT * CalendarMonth.ROWS"),
        )
    }
}
