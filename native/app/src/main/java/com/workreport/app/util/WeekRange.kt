package com.workreport.app.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Date

/**
 * 「本周工作时间」这一整周（周日 ~ 周六）的取数工具（v2.2.0 beta3 起）。
 *
 * ⚠️ 一周七天、周日开头 —— 公司红线，跟旧版 WebView 完全一致。
 * ⚠️ 范围文本格式 `yyyy.MM.dd-yyyy.MM.dd` 会写进 Excel 的 A3 格，格式一个字都不能改。
 *
 * 纯计算，不依赖 Android，可在 JVM 单元测试里直接跑。
 */
object WeekRange {

    /** 某天所在那一周的周日（周日 ~ 周六里的头一天） */
    fun sundayOf(date: Date): Date = DateUtils.getWeekRange(date).first

    /** 那一周的周六 */
    fun saturdayOf(sunday: Date): Date = DateUtils.getWeekRange(sunday).second

    /**
     * 那一周的**周四** —— 默认解压密码的来源。
     *
     * ⚠️ 也就是「起始日 + 4 天」，与已发布的 v2.1.2 规则**逐字一致**。
     *    因为起始日永远是周日，所以「第 4 天」必然就是这一周里的周四。
     */
    fun thursdayOf(sunday: Date): Date = DateUtils.getThursday(sunday)

    /**
     * 范围文本「yyyy.MM.dd-yyyy.MM.dd」——写进 Excel A3 的那一串。
     *
     * ⚠️ 格式必须与旧版**逐字一致**（红线）。
     */
    fun rangeText(sunday: Date): String =
        "${DateUtils.fmtDate(sunday)}-${DateUtils.fmtDate(saturdayOf(sunday))}"

    /** 某天所在那一周的周日（LocalDate 版，给日历用） */
    fun sundayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

    /** java.util.Date → java.time.LocalDate */
    fun toLocalDate(date: Date): LocalDate =
        date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

    /** java.time.LocalDate → java.util.Date */
    fun toDate(date: LocalDate): Date =
        Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant())
}
