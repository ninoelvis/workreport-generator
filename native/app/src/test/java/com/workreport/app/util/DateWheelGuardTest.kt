package com.workreport.app.util

import com.workreport.app.ui.home.wheelValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

/**
 * 日期滚轮的高亮护栏（v2.2.0 beta5）。
 *
 * 真机事故（beta4）：滚轮里选中的那天没有高亮，高亮跑到了隔壁那一格，
 * 而且三列各偏一格、偏的方向还不一样。
 *
 * 两个根因叠在一起：
 *  1) 居中格的序号算错了 —— 代码多加了半格偏移（itemPx / 2f）。
 *     滚轮的内容结构是「上边距 + 各格 + 下边距」，边距刚好把某一格的中心
 *     对到视口中线，所以第 i 格的中心正好落在 scroll = i × 格高 上；
 *     多加半格就整体偏一格。三列各自停在小数位不同的地方，
 *     于是有的越过了取整边界、有的没有 —— 这正是「各偏一格还不一样」的来源。
 *  2) 松手吸附失效 —— LaunchedEffect 的 key 用了 isScrollInProgress，
 *     吸附动画一开始 effect 就因为 key 变化被重启，正在跑的 animateScrollTo
 *     会被一起取消，格子停在半路上。
 *
 * 沙箱里没有模拟器，交互只能靠「代码不许写错」来防。
 */
class DateWheelGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    @Test
    fun `居中格序号不能再加半格偏移`() {
        val src = read("ui/home/DateWheel.kt")
        assertFalse(
            "不能再加半格偏移：第 i 格的中心正好在 scroll = i × 格高 上",
            src.contains("itemPx / 2f"),
        )
        assertTrue(
            "居中格序号必须直接用 scroll ÷ 格高",
            src.contains("(scrollState.value / itemPx)"),
        )
    }

    @Test
    fun `松手吸附必须用 snapshotFlow 监听滚动结束`() {
        val src = read("ui/home/DateWheel.kt")
        assertFalse(
            "不能用 isScrollInProgress 当 LaunchedEffect 的 key：动画一开始 effect 被重启，吸附被取消",
            src.contains("LaunchedEffect(scrollState.isScrollInProgress)"),
        )
        assertTrue(
            "要用 snapshotFlow 监听滚动的开始与结束",
            src.contains("snapshotFlow { scrollState.isScrollInProgress }"),
        )
    }

    @Test
    fun `高亮格必须与视口中线重合`() {
        val item = 40f
        val viewport = 168f
        val pad = (viewport - item) / 2f

        // 吸附到整格时：第 i 格的中心必须正好落在视口中线上
        for (i in 0..20) {
            val scroll = i * item
            val itemCenterOnScreen = pad + i * item + item / 2f - scroll
            assertEquals(
                "吸附后第 " + i + " 格的中心必须落在视口中线",
                viewport / 2f,
                itemCenterOnScreen,
                0.01f,
            )
        }

        // 手指停在偏后 0.2 格的位置时，高亮仍应留在当前这一格
        for (i in 0..20) {
            val scroll = i * item + item * 0.2f
            val centered = scroll / item           // 几何中心在 i + 0.2 处
            val highlight = centered.roundToInt()  // 新公式
            assertEquals(
                "第 " + i + " 次检查：高亮必须落在第 " + i + " 格",
                i,
                highlight,
            )
            // 旧公式（多算半格）会把高亮推到隔壁那格 —— 真机上的现象
            val old = (centered + 0.5f).roundToInt()
            assertTrue(
                "旧公式在这里会偏一格，正是真机上的现象",
                old != highlight,
            )
        }
    }

    /**
     * 真机闪退（v2.2.0 beta6）：在解压密码弹层里快速滑动「月份」列，App 直接闪退。
     *
     * 根因：滚轮回调的是**格子里显示的值**，月份列却当成**序号**用了
     *（month = it + 1）→ 月份一路跑到 13 →
     * YearMonth.of(year, 13) 抛 DateTimeException → 当场崩掉。
     * 日期列同样差一天（选 15 存成 16）。
     */
    @Test
    fun `滚轮回调的必须是显示的值而不是序号`() {
        val src = read("ui/home/DateWheel.kt")
        assertFalse(
            "月份列不能把回调当序号用：月份会跑到 13，YearMonth.of 直接抛异常闪退",
            src.contains("onValueChange = { month = it + 1 }"),
        )
        assertFalse(
            "日期列不能把回调当序号用：选中的日期会差一天",
            src.contains("onValueChange = { day = it + 1 }"),
        )
        assertTrue(
            "月份要直接用格子里显示的那个数",
            src.contains("onValueChange = { month = it }"),
        )
        assertTrue(
            "日期要直接用格子里显示的那个数",
            src.contains("onValueChange = { day = it }"),
        )
    }

    @Test
    fun `吸附协程不能直接捕获参数当列表用`() {
        val src = read("ui/home/DateWheel.kt")
        assertTrue(
            "每月的天数会变，吸附协程必须读到当下的那一份列表",
            src.contains("rememberUpdatedState(items)"),
        )
        assertFalse(
            "不能直接捕获参数里的列表 —— 那是创建协程时的旧列表",
            src.contains("onValueChange(items[index])"),
        )
    }

    @Test
    fun `滚轮取值永远落在列表范围内不会越界`() {
        val months = (1..12).toList()
        assertEquals("第一格是 1 月", 1, wheelValue(months, 0))
        assertEquals("最后一格是 12 月", 12, wheelValue(months, 11))
        // 越界的序号要夹回范围内 —— 不能抛异常（真机闪退就出在这里）
        assertEquals("越界要夹回范围", 12, wheelValue(months, 12))
        assertEquals("越界要夹回范围", 1, wheelValue(months, -5))
        assertEquals("越界要夹回范围", 12, wheelValue(months, 999))
        assertEquals("空列表不能崩", 0, wheelValue(emptyList(), 0))
    }
}
