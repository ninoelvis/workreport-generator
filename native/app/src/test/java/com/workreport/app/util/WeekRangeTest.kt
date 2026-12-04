package com.workreport.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.util.Calendar

/**
 * 「本周工作时间」这一整周的工具（v2.2.0 beta3）。
 */
class WeekRangeTest {

    private fun date(y: Int, m: Int, d: Int): java.util.Date =
        Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d)
        }.time

    @Test
    fun `某天所在的那一周是周日到周六`() {
        // 2026.11.29 是周日
        assertEquals(date(2026, 11, 29), WeekRange.sundayOf(date(2026, 11, 29)))
        // 周一往前找 → 上周日
        assertEquals(date(2026, 11, 29), WeekRange.sundayOf(date(2026, 11, 30)))
        // 周六往后找 → 本周日
        assertEquals(date(2026, 11, 29), WeekRange.sundayOf(date(2026, 12, 5)))
        // 跨月：12.03 属于 11.29 那一周
        assertEquals(date(2026, 11, 29), WeekRange.sundayOf(date(2026, 12, 3)))
    }

    @Test
    fun `周六就是起始日加六天`() {
        assertEquals(date(2026, 12, 5), WeekRange.saturdayOf(date(2026, 11, 29)))
    }

    @Test
    fun `周四就是起始日加四天`() {
        val sunday = date(2026, 11, 29)
        assertEquals(date(2026, 12, 3), WeekRange.thursdayOf(sunday))
        assertEquals("20261203", DateUtils.fmtDate8(WeekRange.thursdayOf(sunday)))
        // 与旧版 getThursday 完全一致
        assertEquals(DateUtils.getThursday(sunday), WeekRange.thursdayOf(sunday))
    }

    @Test
    fun `范围文本格式与旧版逐字一致`() {
        assertEquals("2026.11.29-2026.12.05", WeekRange.rangeText(date(2026, 11, 29)))
        assertEquals("2026.11.22-2026.11.28", WeekRange.rangeText(date(2026, 11, 22)))
        assertEquals("2027.01.03-2027.01.09", WeekRange.rangeText(date(2027, 1, 3)))
    }

    @Test
    fun `范围文本能被旧解析器原样读回来`() {
        val text = WeekRange.rangeText(date(2026, 11, 29))
        val parsed = DateUtils.parseDateRange(text)
        assertNotNull("旧解析器读不回来", parsed)
        assertEquals(date(2026, 11, 29), parsed!!.first)
        assertEquals(date(2026, 12, 5), parsed.second)
    }

    @Test
    fun `LocalDate 与 Date 互转不丢日期`() {
        val d = date(2026, 11, 29)
        assertEquals("2026-11-29", WeekRange.toLocalDate(d).toString())
        assertEquals(
            "2026.11.29",
            DateUtils.fmtDate(WeekRange.toDate(WeekRange.toLocalDate(d))),
        )
    }

    @Test
    fun `LocalDate 版的周日也对`() {
        assertEquals(
            "2026-11-29",
            WeekRange.sundayOf(LocalDate.of(2026, 12, 3)).toString(),
        )
        assertEquals(
            "2026-11-29",
            WeekRange.sundayOf(LocalDate.of(2026, 11, 29)).toString(),
        )
    }
}
