package com.workreport.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * 月视图日历的格子模型（v2.2.0 beta3）。
 */
class CalendarMonthTest {

    private val today = LocalDate.of(2026, 12, 3)

    @Test
    fun `固定42格_翻月时高度不跳`() {
        (2024..2028).forEach { y ->
            (1..12).forEach { m ->
                assertEquals(
                    "${y}年${m}月的格子数不对",
                    42,
                    CalendarMonth.cells(YearMonth.of(y, m), today).size,
                )
            }
        }
    }

    @Test
    fun `第一格是当月1号所在周的周日`() {
        // 2026.11.01 正好是周日 → 第一格就是 11.01
        val november = CalendarMonth.cells(YearMonth.of(2026, 11), today)
        assertEquals(LocalDate.of(2026, 11, 1), november.first().date)
        assertEquals(LocalDate.of(2026, 12, 12), november.last().date)

        // 2026.12.01 是周二 → 第一格往前退两天 = 11.29
        val december = CalendarMonth.cells(YearMonth.of(2026, 12), today)
        assertEquals(LocalDate.of(2026, 11, 29), december.first().date)
    }

    @Test
    fun `跨月的那一周在两个月视图里都在`() {
        val november = CalendarMonth.cells(YearMonth.of(2026, 11), today)
        val december = CalendarMonth.cells(YearMonth.of(2026, 12), today)

        // 11 月视图：第 5 行（index 28~34）就是 11.29 ~ 12.05
        assertEquals(LocalDate.of(2026, 11, 29), november[28].date)
        assertEquals(LocalDate.of(2026, 12, 5), november[34].date)

        // 12 月视图：第 1 行（index 0~6）同样是 11.29 ~ 12.05
        assertEquals(LocalDate.of(2026, 11, 29), december[0].date)
        assertEquals(LocalDate.of(2026, 12, 5), december[6].date)
    }

    @Test
    fun `邻月日期标成不在本月_但照样有格子`() {
        val cells = CalendarMonth.cells(YearMonth.of(2026, 11), today)
        assertTrue(cells.any { !it.inMonth && it.date == LocalDate.of(2026, 12, 5) })
        assertTrue(cells.any { it.inMonth && it.date == LocalDate.of(2026, 11, 1) })
        // 当月的 30 天都在
        assertTrue(cells.any { it.inMonth && it.date == LocalDate.of(2026, 11, 30) })
    }

    @Test
    fun `今天被标出来`() {
        val cells = CalendarMonth.cells(YearMonth.of(2026, 12), today)
        assertTrue(cells.any { it.isToday && it.date == today })
        assertFalse(cells.any { it.isToday && it.date != today })
    }
}
