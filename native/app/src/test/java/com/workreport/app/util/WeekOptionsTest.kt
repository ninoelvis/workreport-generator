package com.workreport.app.util

import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.domain.model.WeekRef
import com.workreport.app.export.ReportNaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * 周次计算与命名覆盖（v2.2.0）。
 *
 * 守三条线：
 *  1. 周次列表里**只出现完整七天的周**（一周七天是红线）；
 *  2. 起始日是周日时，自动周次与旧算法**完全一致**（文件名不变）；
 *  3. 手动指定周次 / 密码时，只有该跟着变的东西变。
 */
class WeekOptionsTest {

    private fun date(y: Int, m: Int, d: Int): java.util.Date =
        Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d)
        }.time

    // ---------- 一周七天 ----------

    @Test
    fun `某月的每一周都必须是完整七天`() {
        val weeks = WeekOptions.ofMonth(2026, 12)
        assertEquals(4, weeks.size)
        weeks.forEach { w ->
            val days = (w.end.time - w.start.time) / (24L * 3600 * 1000)
            assertEquals("第" + w.weekNum + "周不是七天", 6L, days)
            assertEquals(
                "第" + w.weekNum + "周不是从周日开始",
                Calendar.SUNDAY,
                Calendar.getInstance().apply { time = w.start }.get(Calendar.DAY_OF_WEEK),
            )
            assertEquals(
                "第" + w.weekNum + "周不是到周六结束",
                Calendar.SATURDAY,
                Calendar.getInstance().apply { time = w.end }.get(Calendar.DAY_OF_WEEK),
            )
        }
    }

    @Test
    fun `周次列表里不能出现第0周`() {
        // 2026 年 12 月 1 号是周二 → 当月 1 号到首个周日（12.06）之前那一段
        // 只有几天，不能当成一周，所以列表里不能有第 0 周
        val weeks = WeekOptions.ofMonth(2026, 12)
        assertTrue("不该出现第 0 周", weeks.none { it.weekNum == 0 })
        assertEquals(1, weeks.first().weekNum)
    }

    @Test
    fun `跨月的周仍在起始月里编号`() {
        val weeks = WeekOptions.ofMonth(2026, 11)
        assertEquals(5, weeks.size)
        val last = weeks.last()
        assertEquals(5, last.weekNum)
        // 11 月第 5 周 = 11.29 - 12.05（跨到 12 月）
        assertEquals(date(2026, 11, 29), last.start)
        assertEquals(date(2026, 12, 5), last.end)
    }

    // ---------- 自动周次与旧算法一致 ----------

    @Test
    fun `起始日是周日时自动周次与旧算法完全一致`() {
        listOf(
            date(2026, 11, 1), date(2026, 11, 8), date(2026, 11, 15),
            date(2026, 11, 22), date(2026, 11, 29),
            date(2026, 12, 6), date(2026, 12, 13),
        ).forEach { sunday ->
            val expected = DateUtils.getWeekOfMonth(sunday)
            val c = Calendar.getInstance().apply { time = sunday }
            val ref = WeekOptions.normalizeStart(sunday)
            assertEquals(
                "起始日的周次与旧算法不一致",
                WeekRef(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, expected),
                ref,
            )
        }
    }

    @Test
    fun `起始日不是周日時归一化到完整的那一周`() {
        // 2026.12.01 是周二 → 往前找周日 = 11.30 → 那一周是 11.29 - 12.05
        // → 归属「11月第5周」（而不是不完整的「第 0 周」）
        val ref = WeekOptions.normalizeStart(date(2026, 12, 1))
        assertEquals(WeekRef(2026, 11, 5), ref)
        assertTrue("归一化后不该出现第 0 周", ref.weekNum >= 1)
    }

    // ---------- 序列 ----------

    @Test
    fun `下一周按序列顺延_跨月自动进下个月第1周`() {
        assertEquals(
            WeekRef(2026, 12, 2),
            WeekOptions.next(WeekRef(2026, 12, 1)),
        )
        // 12 月最后一周 → 2027 年 1 月第 1 周
        assertEquals(
            WeekRef(2027, 1, 1),
            WeekOptions.next(WeekRef(2026, 12, 4)),
        )
    }

    @Test
    fun `上一周按序列倒退_跨月自动进上个月最后一周`() {
        assertEquals(
            WeekRef(2026, 12, 1),
            WeekOptions.prev(WeekRef(2026, 12, 2)),
        )
        assertEquals(
            WeekRef(2026, 11, 5),
            WeekOptions.prev(WeekRef(2026, 12, 1)),
        )
    }

    @Test
    fun `周次的周四就是默认解压密码的来源`() {
        val option = WeekOptions.ofMonth(2026, 12).first { it.weekNum == 1 }
        assertEquals(date(2026, 12, 10), option.thursday)
        assertEquals("20261210", DateUtils.fmtDate8(option.thursday))
    }

    // ---------- 命名覆盖 ----------

    @Test
    fun `不传覆盖参数时命名与旧版完全一致`() {
        val plan = ReportNaming.plan("张三", "2026.11.29-2026.12.05")
        assertEquals("张三-2026年11月第5周工作报告", plan.baseName)
        assertEquals("张三-2026年11月第5周工作报告.zip", plan.zipFileName)
        assertEquals("张三-2026年11月第5周工作报告.xlsx", plan.xlsxFileName)
        assertEquals("20261203", plan.password)
        assertEquals(2026, plan.year)
        assertEquals(11, plan.month)
        assertEquals(5, plan.weekNum)
    }

    @Test
    fun `手动指定周次后文件名与年月跟着变_密码一个字都不变`() {
        val plan = ReportNaming.plan(
            "张三", "2026.11.29-2026.12.05",
            weekOverride = WeekRef(2026, 12, 1),
        )
        assertEquals("张三-2026年12月第1周工作报告", plan.baseName)
        assertEquals("张三-2026年12月第1周工作报告.zip", plan.zipFileName)
        assertEquals(2026, plan.year)
        assertEquals(12, plan.month)
        assertEquals(1, plan.weekNum)
        // ⚠️ beta3：**周次不再影响密码**。
        // 密码永远是「本周工作时间的周四」= 起始日 + 4 天 = 20261203
        // （而不是 12 月第 1 周的周四 20261210）。
        assertEquals("20261203", plan.password)
    }

    @Test
    fun `手动指定密码时文件名不变`() {
        val plan = ReportNaming.plan(
            "张三", "2026.11.29-2026.12.05",
            passwordOverride = "zhangsan2026",
        )
        assertEquals("张三-2026年11月第5周工作报告.zip", plan.zipFileName)
        assertEquals("zhangsan2026", plan.password)
    }

    @Test
    fun `空白密码按默认值处理`() {
        val plan = ReportNaming.plan(
            "张三", "2026.11.29-2026.12.05",
            passwordOverride = "   ",
        )
        assertEquals("20261203", plan.password)
    }

    @Test
    fun `周次和密码同时手动指定时都以手动值为准`() {
        val plan = ReportNaming.plan(
            "张三", "2026.11.29-2026.12.05",
            weekOverride = WeekRef(2027, 1, 2),
            passwordOverride = "abc",
        )
        assertEquals("张三-2027年1月第2周工作报告.zip", plan.zipFileName)
        assertEquals("abc", plan.password)
    }

    @Test
    fun `周次不存在的历史数据要能兜底不崩`() {
        val plan = ReportNaming.plan(
            "张三", "2026.11.29-2026.12.05",
            weekOverride = WeekRef(2026, 12, 9),
        )
        assertEquals("张三-2026年12月第9周工作报告.zip", plan.zipFileName)
    }


    // ---------- 密码跟随**工作日期**（beta3：周次不再影响密码）----------

    @Test
    fun `手动密码等于默认值时当没改过`() {
        assertNull(WeekOptions.effectivePasswordOverride(null, "20261203"))
        assertNull(WeekOptions.effectivePasswordOverride("", "20261203"))
        assertNull(WeekOptions.effectivePasswordOverride("   ", "20261203"))
        // 跟默认值一模一样 → 等价于没改
        assertNull(WeekOptions.effectivePasswordOverride("20261203", "20261203"))
        // 真的不一样 → 算手动改过
        assertEquals("88888888", WeekOptions.effectivePasswordOverride("88888888", "20261203"))
    }

    @Test
    fun `自定义模式不受相邻周周四启发式影响`() {
        val 范围起始日 = date(2026, 11, 29)
        // 20261210 是「这一周的下一周」的周四 —— 日期模式下算自动带过来的旧值
        assertNull(
            WeekOptions.effectivePasswordOverride(
                "20261210", "20261203", 范围起始日, PasswordMode.DATE,
            ),
        )
        // 但自定义模式是用户自己定的，哪怕恰好是某个周四也得尊重
        assertEquals(
            "20261210",
            WeekOptions.effectivePasswordOverride(
                "20261210", "20261203", 范围起始日, PasswordMode.CUSTOM,
            ),
        )
        // 差两周的周四不在启发式窗口里 → 保留
        assertEquals(
            "20261217",
            WeekOptions.effectivePasswordOverride(
                "20261217", "20261203", 范围起始日, PasswordMode.DATE,
            ),
        )
    }

    @Test
    fun `改工作日期后密码跟着那一周的周四走`() {
        val 十一月末 = date(2026, 11, 22)  // 那一周的周四 = 11.26
        val 十一月底 = date(2026, 11, 29)  // 那一周的周四 = 12.03
        val 密码一 = DateUtils.fmtDate8(WeekRange.thursdayOf(十一月末))
        val 密码二 = DateUtils.fmtDate8(WeekRange.thursdayOf(十一月底))
        assertEquals("20261126", 密码一)
        assertEquals("20261203", 密码二)
        assertTrue("两个工作日期的周四应该不同", 密码一 != 密码二)
        // 没手动改 → 改工作日期后密码就跟着变
        assertNull(WeekOptions.effectivePasswordOverride(null, 密码一, 十一月末))
        assertNull(WeekOptions.effectivePasswordOverride(null, 密码二, 十一月底))
        // 手动改过 → 改工作日期也不影响它
        assertEquals("88888888", WeekOptions.effectivePasswordOverride("88888888", 密码二, 十一月底))
    }

    /**
     * 真实事故复现：用户只是**打开看了一眼**密码弹层。
     *
     * 控件在获得焦点、初始化时会回调一个没变的值，
     * 于是默认密码被当成了「用户手动设的密码」写了下来。
     * 结果：从此改工作日期不再影响密码。
     *
     * 这里守住「旧默认值不算手动修改」这条修复。
     */
    @Test
    fun `只看过密码弹层留下的旧值不算手动修改_改工作日期后自动恢复跟随`() {
        // 用户只是打开过密码弹层，控件把当时的默认值回调了回来 —— 于是锁死。
        val 锁死值 = "20261210"
        // 现在工作日期挪到了 11.29 那一周（默认密码 = 20261203）
        val 范围起始日 = date(2026, 11, 29)
        // 锁死值是「下一周的周四」→ 判定为自动带过来的默认值，不是用户改的
        assertNull(
            WeekOptions.effectivePasswordOverride(锁死值, "20261203", 范围起始日, PasswordMode.DATE),
        )
        // 真正手动改的（比如 88888888）→ 保留，不受影响
        assertEquals(
            "88888888",
            WeekOptions.effectivePasswordOverride("88888888", "20261203", 范围起始日, PasswordMode.DATE),
        )
        // 用户手动填的日期恰好不是周四 → 也保留
        assertEquals(
            "20261225",
            WeekOptions.effectivePasswordOverride("20261225", "20261203", 范围起始日, PasswordMode.DATE),
        )
    }
}