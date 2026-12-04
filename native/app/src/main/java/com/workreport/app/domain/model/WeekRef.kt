package com.workreport.app.domain.model

/**
 * 「某年某月的第几周」——周次三元组（v2.2.0 起）。
 *
 * 之所以要把它单独拎出来，是因为周次从「跟着日期走」变成了**可手动指定**：
 * 跨月的周（比如 2026.11.29 - 12.05）默认算「11月第5周」，
 * 但用户可以改成「12月第1周」，文件名与 Excel 标题的月份跟着一起改。
 *
 * @param year 年，如 2026
 * @param month 月，1-12
 * @param weekNum 月内第几周（1 起步）
 */
data class WeekRef(
    val year: Int,
    val month: Int,
    val weekNum: Int,
) {
    /** 「2026年12月第1周」——写进文件名与界面 */
    val label: String get() = "${year}年${month}月第${weekNum}周"

    /** 「12月第1周」——界面里空间紧张时用 */
    val shortLabel: String get() = "${month}月第${weekNum}周"
}
