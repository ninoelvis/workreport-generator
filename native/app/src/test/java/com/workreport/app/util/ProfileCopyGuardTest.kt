package com.workreport.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 「我的」页文案的正式化护栏（v2.2.0 正式版）。
 *
 * 用户要求：把「我的」页每一项下面的描述文字改成**官方正式**的说法。
 * 这里把口语化的旧文案钉死，以后不许改回去；
 * 同时确认正式文案确实写上了（避免「改完文案忘了贴」）。
 */
class ProfileCopyGuardTest {

    private val src: String =
        File("src/main/java/com/workreport/app/ui/profile/ProfileScreen.kt").readText()

    @Test
    fun `我的页不再用口语化描述`() {
        listOf(
            "姓名，用于生成文件名",
            "把常写的重复内容存成模板",
            "「纪委」自动变",
            "自己挑一个文件夹",
            "浅色 / 深色 / 跟随系统",
            "生成后是否自动拉起邮箱",
            "选好周几",
            "看看这个版本都改了什么",
            "导出/恢复个人配置",
            "清除本机保存的所有数据",
            "版本号、仓库地址与免责声明",
        ).forEach { old ->
            assertFalse("「我的」页不要用口语化描述：$old", src.contains(old))
        }
    }

    @Test
    fun `我的页每一项都配上正式说明`() {
        listOf(
            "用于生成周报文件名",
            "常用工作与计划内容的模板，支持一键插入",
            "导出前自动执行的敏感词替换规则",
            "周报压缩包的保存位置",
            "生成完成后是否自动打开邮箱",
            "按周定时提醒填写周报",
            "功能说明与版本更新记录",
            "导出与恢复个人配置（加密 ZIP）",
            "清除本机保存的全部数据",
            "版本信息、仓库地址与免责声明",
        ).forEach { now ->
            assertTrue("「我的」页缺少正式说明：$now", src.contains(now))
        }
    }

    @Test
    fun `外观这一项不再重复右侧的当前值`() {
        val i = src.indexOf("title = \"外观\"")
        assertTrue("「我的」页要有「外观」这一项", i >= 0)
        val row = src.substring(i, minOf(src.length, i + 320))
        assertFalse(
            "「外观」的说明不要和右侧当前值重复",
            row.contains("浅色 / 深色 / 跟随系统"),
        )
    }
}
