package com.workreport.app.util

import com.workreport.app.domain.model.WeekRef
import com.workreport.app.export.ReportNaming
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * beta3 的核心规则：**周次与解压密码彻底解耦**。
 *
 *  - 周次只是「这一周叫什么名字」→ 只影响文件名年月周 + Excel 标题月份；
 *  - 解压密码只跟着「本周工作时间」走 → 起始日 + 4 天（那一周的周四）。
 *
 * 这几条是用户明确要求的，每一条都有测试守着。
 */
class WeekDecouplingTest {

    @Test
    fun `改周次不动密码`() {
        val range = "2026.11.29-2026.12.05"
        val 自动 = ReportNaming.plan("张三", range)
        val 手动 = ReportNaming.plan("张三", range, WeekRef(2026, 12, 1))
        // 文件名的年月周变了
        assertEquals("张三-2026年11月第5周工作报告", 自动.baseName)
        assertEquals("张三-2026年12月第1周工作报告", 手动.baseName)
        // 密码一个字符都没变
        assertEquals("20261203", 自动.password)
        assertEquals("20261203", 手动.password)
    }

    @Test
    fun `改工作日期密码跟着变`() {
        val a = ReportNaming.plan("张三", "2026.11.22-2026.11.28")
        val b = ReportNaming.plan("张三", "2026.11.29-2026.12.05")
        assertEquals("20261126", a.password)
        assertEquals("20261203", b.password)
    }

    @Test
    fun `手动指定周次时改工作日期_文件名不动_密码跟着变`() {
        val manual = WeekRef(2026, 12, 1)
        val a = ReportNaming.plan("张三", "2026.11.29-2026.12.05", manual)
        val b = ReportNaming.plan("张三", "2026.11.22-2026.11.28", manual)
        // 手动指定过 → 年月周一直是用户给的那个
        assertEquals(a.baseName, b.baseName)
        assertEquals("张三-2026年12月第1周工作报告", b.baseName)
        // 但密码跟着工作日期走
        assertEquals("20261203", a.password)
        assertEquals("20261126", b.password)
    }

    @Test
    fun `手动密码优先_且不改变文件名格式`() {
        val p = ReportNaming.plan("张三", "2026.11.29-2026.12.05", WeekRef(2026, 12, 1), "88888888")
        assertEquals("88888888", p.password)
        assertEquals("张三-2026年12月第1周工作报告.zip", p.zipFileName)
        assertEquals("张三-2026年12月第1周工作报告.xlsx", p.xlsxFileName)
    }

    @Test
    fun `空白密码按默认值处理`() {
        val p = ReportNaming.plan("张三", "2026.11.29-2026.12.05", null, "   ")
        assertEquals("20261203", p.password)
    }
}
