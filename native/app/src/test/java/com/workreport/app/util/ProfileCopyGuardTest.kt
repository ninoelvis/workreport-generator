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
 *
 * 覆盖范围：主页面 + 各配置子页面的说明文字 + 快捷模板空状态提示。
 */
class ProfileCopyGuardTest {

    private val src: String =
        File("src/main/java/com/workreport/app/ui/profile/ProfileScreen.kt").readText()

    private val pages: String =
        File("src/main/java/com/workreport/app/ui/profile/ProfilePages.kt").readText()

    private val chips: String =
        File("src/main/java/com/workreport/app/ui/common/ShortcutChips.kt").readText()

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

    @Test
    fun `配置子页面的说明也是正式表述`() {
        listOf(
            "姓名会用在生成的压缩包文件名里",
            "生成后自动拉起邮箱",
            "自己挑一个文件夹存压缩包",
            "给同事用",
        ).forEach { old ->
            assertFalse("配置子页面不要用口语化说明：$old", pages.contains(old))
        }
        listOf(
            "用于生成周报文件名",
            "生成完成后自动打开邮箱",
            "周报压缩包的保存位置",
        ).forEach { now ->
            assertTrue("配置子页面缺少正式说明：$now", pages.contains(now))
        }
    }

    @Test
    fun `快捷模板空状态提示也是正式表述`() {
        assertFalse(
            "空状态提示不要用口语化说法",
            chips.contains("把常写的重复内容存成模板"),
        )
        assertTrue(
            "空状态提示应改成正式表述",
            chips.contains("还没有快捷模板。可在「我的」页新建常用内容模板后一键插入。"),
        )
    }
}
