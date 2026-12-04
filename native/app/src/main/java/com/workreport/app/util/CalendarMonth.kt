package com.workreport.app.util

import java.time.LocalDate
import java.time.YearMonth

/**
 * 月视图日历的一格（v2.2.0 beta3）。
 *
 * @param date 这一格代表的日期
 * @param inMonth 是否属于当前显示的那个月（不属于就是「邻月日期」，灰着显示但**照样能点**）
 * @param isToday 是否是今天
 */
data class CalendarCell(
    val date: LocalDate,
    val inMonth: Boolean,
    val isToday: Boolean,
)

/**
 * 月视图的格子模型。
 *
 * 固定 **6 行 × 7 列 = 42 格**，有两个理由：
 *
 *  1. **翻月时高度不跳**：两个月份是叠在一起滑动的，
 *     高度必须一样，否则滑动过程中整个弹层会抖。
 *  2. **跨月的那一周在两个月视图里都能高亮**：
 *     前后补上邻月日期，11.29 ~ 12.05 那一周在 11 月页和 12 月页
 *     显示的都是同一条色带。
 */
object CalendarMonth {

    const val ROWS = 6
    const val COLS = 7

    /** 某个月的 42 个格子（从当月 1 号所在周的周日开始排） */
    fun cells(month: YearMonth, today: LocalDate): List<CalendarCell> {
        val first = month.atDay(1)
        // DayOfWeek：周一=1 … 周日=7；周日要排在最左边，所以对 7 取模
        val leading = first.dayOfWeek.value % 7
        val start = first.minusDays(leading.toLong())
        return (0 until ROWS * COLS).map { i ->
            val date = start.plusDays(i.toLong())
            CalendarCell(
                date = date,
                inMonth = YearMonth.from(date) == month,
                isToday = date == today,
            )
        }
    }
}
