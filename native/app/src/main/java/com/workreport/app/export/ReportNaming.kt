package com.workreport.app.export

import com.workreport.app.domain.model.WeekRef
import com.workreport.app.util.DateUtils
import java.util.Calendar

/**
 * 导出命名与密码规则。
 *
 * ⚠️ 这里是**用户可见的产物规则**，与 WebView 旧版一字不差：
 *
 * - ZIP 文件名：`{姓名或"姓名"}-{YYYY}年{M}月第{N}周工作报告.zip`（月份不补零）
 * - ZIP 内文件：同名 `.xlsx`
 * - 解压密码：本周周四的 `yyyyMMdd`
 * - N = 该周周日落在当月的第几周（从当月第一个周日起数）
 *
 * 抽成纯函数是为了能直接跑单元测试，避免改动时悄悄破坏兼容性。
 *
 * ── v2.2.0：周次与密码可以手动指定 ──
 *
 * 新增两个**可选**参数，两个都是 `null` 时行为与旧版**一字不差**
 * （默认导出产物逐字节不变，有单元测试守着）。
 *
 *  - [weekOverride]：手动指定周次（年+月+第几周）。
 *    跨月的周默认算「11月第5周」，用户可以改成「12月第1周」——
 *    文件名里的年月周会跟着变，**文件名格式一个字都不改**。
 *  - [passwordOverride]：手动指定解压密码。
 *    不指定时取「**本周工作时间**」的周四日期；指定了就用用户的。
 *
 * ⚠️ v2.2.0 beta3 起：**周次与密码彻底解耦**。
 *    改周次**不会**改密码 —— 密码只跟着「本周工作时间」走。
 *    （beta2 里周次还能改密码，那条路已经拿掉，单元测试守着。）
 */
object ReportNaming {

    /** 一次导出的命名结果 */
    data class Plan(
        /** 不含扩展名，例如「张三-2026年10月第3周工作报告」 */
        val baseName: String,
        /** 加密 zip 的文件名 */
        val zipFileName: String,
        /** zip 内部 xlsx 的文件名 */
        val xlsxFileName: String,
        /** 解压密码 */
        val password: String,
        val year: Int,
        val month: Int,
        val weekNum: Int,
    )

    /**
     * 根据姓名与本周工作时间算出命名与密码。
     *
     * @param timeRangeText 形如 `2026.10.19-2026.10.25`
     * @param weekOverride 手动指定的周次；null = 按时间范围自动算（旧版行为）
     * @param passwordOverride 手动指定的解压密码；null = 取该周周四日期
     * @throws IllegalArgumentException 时间格式不对
     */
    fun plan(
        userName: String,
        timeRangeText: String,
        weekOverride: WeekRef? = null,
        passwordOverride: String? = null,
    ): Plan {
        val parsed = DateUtils.parseDateRange(timeRangeText)
            ?: throw IllegalArgumentException("请输入正确格式的工作时间（yyyy.MM.dd-yyyy.MM.dd）")

        val sunday = parsed.first
        val thursday = DateUtils.getThursday(sunday)
        val autoPassword = DateUtils.fmtDate8(thursday)
        val autoWeekNum = DateUtils.getWeekOfMonth(sunday)

        val calendar = Calendar.getInstance().apply { time = sunday }
        val year = weekOverride?.year ?: calendar.get(Calendar.YEAR)
        val month = weekOverride?.month ?: (calendar.get(Calendar.MONTH) + 1)
        val weekNum = weekOverride?.weekNum ?: autoWeekNum

        // 密码优先级：手动指定 > 本周工作时间的周四
        //
        // ⚠️ v2.2.0 beta3：**周次不再影响密码**。
        //
        //    周次只是「这一周叫什么名字」—— 只改文件名的年月周和 Excel 标题的月份。
        //    密码永远跟着「本周工作时间」走：起始日 + 4 天（就是那一周的周四），
        //    跟已发布的 v2.1.2 规则**逐字节一致**。
        val password = passwordOverride?.takeIf { it.isNotBlank() } ?: autoPassword

        val name = userName.trim().ifEmpty { "姓名" }
        val baseName = "${name}-${year}年${month}月第${weekNum}周工作报告"

        return Plan(
            baseName = baseName,
            zipFileName = "$baseName.zip",
            xlsxFileName = "$baseName.xlsx",
            password = password,
            year = year,
            month = month,
            weekNum = weekNum,
        )
    }
}
