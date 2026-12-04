package com.workreport.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 界面文案的正式化护栏（v2.2.0 beta5）。
 *
 * 原则：卡片上只留「名称 + 当前值」，
 * 解释性文字统一放在点击后弹出的面板里，并且用正式表述，不用口语。
 */
class HomeCopyGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    @Test
    fun `填写周报下方的说明要用正式表述`() {
        val src = read("ui/home/HomeScreen.kt")
        assertTrue(
            "「填写周报」卡片下方的说明要用正式表述",
            src.contains("退出应用后可继续编辑；生成压缩包后自动清除。"),
        )
        assertTrue(
            "v2.2.0 beta12：要显示草稿的自动保存状态与上次编辑时间",
            src.contains("草稿已自动保存 · 上次编辑于 "),
        )
        assertFalse(
            "不要用口语化的旧说法",
            src.contains("填的内容会自动暂存在本机"),
        )
    }
}
