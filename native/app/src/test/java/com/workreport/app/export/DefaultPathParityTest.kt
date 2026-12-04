package com.workreport.app.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 「默认路径产物对拍」（v2.2.0 新增）。
 *
 * v2.2.0 给 ReportNaming.plan 加了 weekOverride / passwordOverride 两个
 * **可选**参数。这里用旧版实现做逐字段对拍，证明：
 *
 *   **不传覆盖参数时，文件名（zip 名、xlsx 名）与解压密码，
 *    与已发布的 v2.1.2 完全一致 —— 一个字符都没变。**
 *
 * 对拍对象 [ReportNamingLegacyV212] 是由 tools/check_redline_v220.py
 * 从 **v2.1.2 基准源码**自动生成的旧版实现，
 * 核验脚本会证明「去掉 banner + 把对象名改回去」后与基准逐字节相同，
 * 所以这里的对拍等于直接跟 v2.1.2 对拍。
 */
class DefaultPathParityTest {

    private fun fmt(d: Date): String =
        SimpleDateFormat("yyyy.MM.dd", Locale.CHINA).format(d)

    /**
     * 覆盖 2025-01 ~ 2027-12 的每一周，
     * 外加每个周日起始日往后推 3 天的「非周日起始」情况
     * （那种情况旧算法会算出「第 0 周」，行为也必须原样保持）。
     */
    private fun ranges(): List<String> {
        val out = ArrayList<String>()
        val cal = Calendar.getInstance().apply {
            clear()
            set(2025, 0, 5, 0, 0, 0) // 2025-01-05 是周日
        }
        while (cal.get(Calendar.YEAR) <= 2027) {
            val s = cal.time
            val e = Calendar.getInstance().apply {
                time = s
                add(Calendar.DAY_OF_MONTH, 6)
            }.time
            out.add(fmt(s) + "-" + fmt(e))
            val s2 = Calendar.getInstance().apply {
                time = s
                add(Calendar.DAY_OF_MONTH, 3)
            }.time
            out.add(fmt(s2) + "-" + fmt(e))
            cal.add(Calendar.DAY_OF_MONTH, 7)
        }
        return out
    }

    @Test
    fun `不传覆盖参数时_命名与密码与 v212 逐字段一致`() {
        val users = listOf("张三", "李四", "欧阳明", "  ", "")
        var checked = 0
        for (range in ranges()) {
            for (user in users) {
                val old = ReportNamingLegacyV212.plan(user, range)
                val now = ReportNaming.plan(user, range)
                assertEquals("baseName 不一致：$user / $range", old.baseName, now.baseName)
                assertEquals("zipFileName 不一致：$user / $range", old.zipFileName, now.zipFileName)
                assertEquals("xlsxFileName 不一致：$user / $range", old.xlsxFileName, now.xlsxFileName)
                assertEquals("password 不一致：$user / $range", old.password, now.password)
                assertEquals("year 不一致：$user / $range", old.year, now.year)
                assertEquals("month 不一致：$user / $range", old.month, now.month)
                assertEquals("weekNum 不一致：$user / $range", old.weekNum, now.weekNum)
                checked++
            }
        }
        assertTrue("对拍样本太少，说明测试没跑起来：$checked", checked > 1000)
    }

    @Test
    fun `显式传 null 覆盖参数时_与旧版仍完全一致`() {
        val range = "2026.11.29-2026.12.05"
        val old = ReportNamingLegacyV212.plan("张三", range)
        val now = ReportNaming.plan("张三", range, null, null)
        assertEquals(old.baseName, now.baseName)
        assertEquals(old.zipFileName, now.zipFileName)
        assertEquals(old.xlsxFileName, now.xlsxFileName)
        assertEquals(old.password, now.password)
        assertEquals(old.year, now.year)
        assertEquals(old.month, now.month)
        assertEquals(old.weekNum, now.weekNum)
    }

    @Test
    fun `手动周次只改文件名_密码一个字符都不变`() {
        val range = "2026.11.29-2026.12.05"
        val base = ReportNaming.plan("张三", range)
        val moved = ReportNaming.plan(
            "张三", range,
            com.workreport.app.domain.model.WeekRef(2026, 12, 1),
            null,
        )
        // 仍然是同一个格式，只是年月周换了
        assertEquals("张三-2026年12月第1周工作报告", moved.baseName)
        assertEquals(moved.baseName + ".zip", moved.zipFileName)
        assertEquals(moved.baseName + ".xlsx", moved.xlsxFileName)
        // ⚠️ beta3：周次**不再影响密码**。
        // 密码永远跟着「本周工作时间」走 —— 这一周的周四 = 20261203。
        assertEquals("20261203", moved.password)
        assertEquals(base.password, moved.password)
        // 旧的那一份不受影响
        assertEquals("张三-2026年11月第5周工作报告", base.baseName)
    }

    @Test
    fun `手动密码优先于默认值_且不改变文件名`() {
        val range = "2026.11.29-2026.12.05"
        val p = ReportNaming.plan("张三", range, null, "zhangsan2026")
        assertEquals("zhangsan2026", p.password)
        assertEquals("张三-2026年11月第5周工作报告", p.baseName)
    }
}
