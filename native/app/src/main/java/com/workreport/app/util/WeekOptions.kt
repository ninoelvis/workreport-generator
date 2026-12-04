package com.workreport.app.util

import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.domain.model.WeekRef
import java.util.Calendar
import java.util.Date

/**
 * 「某个月有哪几周」的计算（v2.2.0 起）。
 *
 * ⚠️ 语义必须与 [DateUtils.getWeekOfMonth] **完全一致**，
 *    否则会出现「界面上选第 3 周、文件里却写成第 2 周」这种致命的不一致。
 *
 * App 的「一周」是**周日 ~ 周六**，而且**一周就是七天**（公司红线）：
 *  - 当月第一个周日 → 第 1 周
 *  - 第一个周日 + 7 天 → 第 2 周，以此类推
 *
 * 2026 年 11 月：
 * ```
 *   第 1 周  11.01 - 11.07
 *   第 2 周  11.08 - 11.14
 *   第 3 周  11.15 - 11.21
 *   第 4 周  11.22 - 11.28
 *   第 5 周  11.29 - 12.05   ← 跨到 12 月，但仍算 11 月的第 5 周
 * ```
 *
 * 2026 年 12 月：
 * ```
 *   第 1 周  12.06 - 12.12
 *   第 2 周  12.13 - 12.19
 *   第 3 周  12.20 - 12.26
 *   第 4 周  12.27 - 01.02
 * ```
 *
 * ⚠️ 这里**不生成「第 0 周」**：[DateUtils.getWeekOfMonth] 在起始日不是周日时
 *    会算出 0，那一段是「当月 1 号到第一个周日之前」，只有几天，**不是一周**。
 *    一周七天是红线，所以那一段不进可选列表；
 *    万一遇到（用户手打了非周日起始的工作时间），由 [normalizeStart] 归一化到完整周。
 *
 * 纯计算，不依赖 Android，可在 JVM 单元测试里直接跑。
 */
object WeekOptions {

    /**
     * 某一「第 N 周」的区间。
     *
     * @param weekNum 月内第几周（从 1 起步）
     * @param start 该周的第一天（周日）
     * @param end 该周的最后一天（周六）
     */
    data class WeekOption(
        val weekNum: Int,
        val year: Int,
        val month: Int,
        val start: Date,
        val end: Date,
    ) {
        /** 「第 3 周」 */
        val label: String get() = "第${weekNum}周"

        /** 「11.29 - 12.05」——同年时省略年份 */
        val rangeText: String get() {
            val s = Calendar.getInstance().apply { time = start }
            val e = Calendar.getInstance().apply { time = end }
            val sm = s.get(Calendar.MONTH) + 1
            val em = e.get(Calendar.MONTH) + 1
            val sy = s.get(Calendar.YEAR)
            val ey = e.get(Calendar.YEAR)
            val a = "%02d.%02d".format(sm, s.get(Calendar.DAY_OF_MONTH))
            val b = "%02d.%02d".format(em, e.get(Calendar.DAY_OF_MONTH))
            return if (sy == ey) "$a - $b" else "%04d.%s - %04d.%s".format(sy, a, ey, b)
        }

        /** 这一周对应的周次三元组 */
        val ref: WeekRef get() = WeekRef(year, month, weekNum)

        /** 这一周的周四（默认解压密码取它的日期） */
        val thursday: Date
            get() = Calendar.getInstance().apply {
                time = start
                add(Calendar.DAY_OF_MONTH, 4)
            }.time
    }

    /**
     * 某年某月的所有**完整七天**的周，按时间升序。
     *
     * 典型是 4 ~ 5 周。
     */
    fun ofMonth(year: Int, month: Int): List<WeekOption> {
        if (month !in 1..12) return emptyList()
        val firstSunday = firstSundayOf(year, month) ?: return emptyList()
        // 当月最后一天
        //
        // ⚠️ 别写成 set(1号) + add(-1天) —— 那是**上个月**的最后一天。
        //    正确写法：先跳到下个月 1 号，再退回一天。
        val lastDay = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, 1)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        val out = ArrayList<WeekOption>()
        val cursor = Calendar.getInstance().apply { time = firstSunday.time }
        var weekNum = 1
        while (!cursor.after(lastDay)) {
            val weekEnd = Calendar.getInstance().apply {
                time = cursor.time
                add(Calendar.DAY_OF_MONTH, 6)
            }
            out += WeekOption(weekNum, year, month, cursor.time, weekEnd.time)
            cursor.add(Calendar.DAY_OF_MONTH, 7)
            weekNum++
        }
        return out
    }

    /**
     * 某个日期落在哪一周（**完整七天**的那一周）。
     *
     * 用的是 [DateUtils.getWeekOfMonth]，保证与命名规则完全一致。
     */
    fun weekOf(date: Date): WeekOption? {
        val c = Calendar.getInstance().apply { time = date }
        val year = c.get(Calendar.YEAR)
        val month = c.get(Calendar.MONTH) + 1
        val weekNum = DateUtils.getWeekOfMonth(date)
        if (weekNum <= 0) return null
        return ofMonth(year, month).firstOrNull { it.weekNum == weekNum }
    }

    /**
     * 自动周次 —— 与旧版 [DateUtils.getWeekOfMonth] **逐字一致**。
     *
     * ⚠️ 这个函数是「导出文件名与旧版一模一样」的保证：
     *    文件名里的「第 N 周」当年就是这么算的，
     *    这里必须用同一个算法、同一个起始日，不能自己另算一套。
     *
     * 正常情况下（起始日就是周日）它与 [normalizeStart] 的结果完全相同；
     * 差别只在「起始日不是周日、且当月第一个周日还没到」的那种边界数据上 ——
     * 那种数据旧版算「第 0 周」，这里也保持「第 0 周」，不擅自改。
     */
    fun weekRefOf(start: Date): WeekRef {
        val c = Calendar.getInstance().apply { time = start }
        return WeekRef(
            year = c.get(Calendar.YEAR),
            month = c.get(Calendar.MONTH) + 1,
            weekNum = DateUtils.getWeekOfMonth(start),
        )
    }

    /**
     * **归一化**：把任意起始日换算成它所在的**完整一周**。
     *
     * App 的一周从**周日**开始，所以起始日往前找最近的那个周日就是这一周的头。
     *
     * 例：2026.12.01（周二）→ 往前找周日 = 11.30 → 那一周是 11.29 - 12.05
     *     → 归属「11月第5周」。
     *
     * ⚠️ 这一步是为了守住「一周就是七天」的红线：
     *    [DateUtils.getWeekOfMonth] 在起始日不是周日时会算出「第 0 周」，
     *    那一段只有几天，不能当成一周用。
     *
     * ⚠️ 起始日**就是周日**时（正常情况），这里的结果与
     *    [DateUtils.getWeekOfMonth] **完全一致** —— 导出的文件名不会变。
     */
    fun normalizeStart(start: Date): WeekRef {
        val c = Calendar.getInstance().apply { time = start }
        val back = c.get(Calendar.DAY_OF_WEEK) - 1
        val sunday = Calendar.getInstance().apply {
            time = start
            add(Calendar.DAY_OF_MONTH, -back)
        }.time
        val weekNum = DateUtils.getWeekOfMonth(sunday)
        val sc = Calendar.getInstance().apply { time = sunday }
        return WeekRef(
            year = sc.get(Calendar.YEAR),
            month = sc.get(Calendar.MONTH) + 1,
            weekNum = if (weekNum <= 0) 1 else weekNum,
        )
    }

    /**
     * 序列的下一周。
     *
     * 跨月时自动进入下个月的第 1 周：
     * 12月第4周（12.27 - 01.02）的下一周 → 2027年1月第1周。
     */
    fun next(ref: WeekRef): WeekRef {
        val weeks = ofMonth(ref.year, ref.month)
        val idx = weeks.indexOfFirst { it.weekNum == ref.weekNum }
        if (idx >= 0 && idx + 1 < weeks.size) return weeks[idx + 1].ref
        val nextMonth = Calendar.getInstance().apply {
            clear()
            set(ref.year, ref.month - 1, 1)
            add(Calendar.MONTH, 1)
        }
        val first = ofMonth(nextMonth.get(Calendar.YEAR), nextMonth.get(Calendar.MONTH) + 1)
        return first.firstOrNull()?.ref ?: ref
    }

    /** 序列的上一周 */
    fun prev(ref: WeekRef): WeekRef {
        val weeks = ofMonth(ref.year, ref.month)
        val idx = weeks.indexOfFirst { it.weekNum == ref.weekNum }
        if (idx > 0) return weeks[idx - 1].ref
        val prevMonth = Calendar.getInstance().apply {
            clear()
            set(ref.year, ref.month - 1, 1)
            add(Calendar.MONTH, -1)
        }
        val last = ofMonth(prevMonth.get(Calendar.YEAR), prevMonth.get(Calendar.MONTH) + 1)
        return last.lastOrNull()?.ref ?: ref
    }

    /**
     * 某个周次对应的那一周（含周四，用于默认密码）。
     *
     * 找不到该周次（历史数据里出现不存在的周号）时，
     * 兜底按「该月第一个周日 + (N-1)*7 天」算。
     */
    fun optionOf(ref: WeekRef): WeekOption? {
        val hit = ofMonth(ref.year, ref.month).firstOrNull { it.weekNum == ref.weekNum }
        if (hit != null) return hit
        val firstSunday = firstSundayOf(ref.year, ref.month) ?: return null
        val start = Calendar.getInstance().apply {
            time = firstSunday.time
            add(Calendar.DAY_OF_MONTH, 7 * (ref.weekNum - 1))
        }.time
        val end = Calendar.getInstance().apply {
            time = start
            add(Calendar.DAY_OF_MONTH, 6)
        }.time
        return WeekOption(ref.weekNum, ref.year, ref.month, start, end)
    }

    /**
     * 某一周对应的时间范围文本，形如 `2026.11.29-2026.12.05`。
     *
     * ⚠️ 格式必须与用户手填时用的默认格式**逐字一致** ——
     *    这段文本会写进 Excel 的 A3 格（红线）。
     */
    fun timeRangeText(option: WeekOption): String =
        "${DateUtils.fmtDate(option.start)}-${DateUtils.fmtDate(option.end)}"

    /**
     * 判定「手动密码」是不是**真的**跟默认值不一样。
     *
     * 返回**有效**的手动密码；没有手动密码、或者它其实就等于默认值，
     * 一律返回 null —— 也就是「当作用户没改过，密码继续跟随本周工作时间」。
     *
     * ⚠️ 为什么需要这个判断：
     *    UI 控件在**获得焦点、移动光标、初始化**时也可能把值回调上来
     *    （文本一个字没变）。如果那时就把值当成「用户手动设的密码」写下来，
     *    密码会被锁死 —— 用户只是打开看了一眼密码弹层，
     *    此后改工作日期就不再影响密码。
     *
     * ⚠️ v2.2.0 beta3：密码跟的是**本周工作时间**，不是周次。
     *    所以「相邻周」也按工作时间的这一周 ±7 天来算。
     *
     * 这个判断放在**纯函数**里，方便单元测试守住。
     *
     * @param override 界面回调上来的值
     * @param autoPassword 当前默认密码（本周工作时间的周四）
     * @param rangeStart 本周工作时间的起始日（周日）
     * @param mode 密码模式
     */
    fun effectivePasswordOverride(
        override: String?,
        autoPassword: String,
        rangeStart: Date? = null,
        mode: PasswordMode = PasswordMode.DATE,
    ): String? {
        if (override.isNullOrBlank()) return null
        // 跟当前默认值一模一样 → 等价于没改
        if (override == autoPassword) return null
        // 等于「这一周 / 上一周 / 下一周」的周四日期 → 判定为自动带过来的旧默认值
        //（老版本 beta 的用户只是打开过密码弹层，就会留下这种值）
        //
        // ⚠️ 这条启发式**只对日期密码模式生效**：
        //    自定义密码是用户自己定的，哪怕恰好是某个周四的日期，
        //    也得尊重用户的意愿，不能当成"没改过"。
        if (mode == PasswordMode.DATE &&
            rangeStart != null &&
            isThursdayOfNearbyWeek(override, rangeStart)
        ) {
            return null
        }
        return override
    }

    /** 这个 8 位日期是不是「本周工作时间的这一周 / 上一周 / 下一周」的周四 */
    private fun isThursdayOfNearbyWeek(value: String, rangeStart: Date): Boolean {
        val sunday = WeekRange.sundayOf(rangeStart)
        return listOf(-7, 0, 7).any { offset ->
            val thursday = Calendar.getInstance().apply {
                time = sunday
                add(Calendar.DAY_OF_MONTH, 4 + offset)
            }.time
            DateUtils.fmtDate8(thursday) == value
        }
    }

    /** 当月第一个周日 */
    private fun firstSundayOf(year: Int, month: Int): Calendar? {
        val c = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        var guard = 0
        while (c.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY && guard < 40) {
            c.add(Calendar.DAY_OF_MONTH, 1)
            guard++
        }
        return if (guard < 40) c else null
    }
}
