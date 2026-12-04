package com.workreport.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 开发者工具护栏（v2.2.0 beta11）。
 *
 * 开发者页（隐藏入口：我的 → 关于 → 连点版本号 7 次）这一轮加了三块：
 *  1. 新界面预览：三个新弹层直接在这里打开，不用回首页；
 *  2. 周次 / 密码换算自检：证明「周次不影响密码」；
 *  3. 调试开关：强制告警 + 强制日期密码模式。
 *
 * ⚠️ 开关**默认全关**，且只活在本次运行里（不写进设置、不进备份）。
 */
class DevToolsGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    @Test
    fun `开发者页要有三个新入口`() {
        val src = read("ui/debug/DebugPage.kt")
        assertTrue("要有「新界面预览」卡片", src.contains("v2.2.0 新界面预览"))
        assertTrue("要有「周次与密码换算自检」卡片", src.contains("周次与密码换算自检"))
        assertTrue("要有「调试开关」卡片", src.contains("调试开关（默认全关）"))
    }

    @Test
    fun `三个新弹层都能在开发者页直接预览`() {
        val src = read("ui/debug/DebugPage.kt")
        assertTrue("日历弹层预览", src.contains("WeekCalendarSheet("))
        assertTrue("周次弹层预览", src.contains("WeekPickerSheet("))
        assertTrue("密码弹层预览", src.contains("PasswordSheet("))
    }

    @Test
    fun `换算自检必须走真实的命名逻辑`() {
        val src = read("ui/debug/DebugPage.kt")
        assertTrue(
            "自检必须调用真正的 ReportNaming.plan，否则测的就不是导出用的那套",
            src.contains("ReportNaming.plan("),
        )
    }

    @Test
    fun `调试开关默认全关`() {
        val src = read("ui/common/DevFlags.kt")
        val flags = Regex("var (\\w+) by mutableStateOf\\((\\w+)\\)")
            .findAll(src)
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()
        assertTrue("DevFlags 至少要有两个开关", flags.size >= 2)
        flags.forEach { (name, value) ->
            assertEquals("$name 默认必须是关的", "false", value)
        }
    }

    @Test
    fun `开关不写进设置也不进备份`() {
        val src = read("ui/common/DevFlags.kt")
        assertFalse("开关不能持久化（否则会污染用户设置）", src.contains("DataStore"))
        assertFalse("开关不能进备份", src.contains("Backup"))
        assertFalse("开关不能进配置快照", src.contains("ConfigSnapshot"))
    }
}
