package com.workreport.app.data.local

import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.domain.model.WeekRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/**
 * 草稿存取往返 —— 用户的核心诉求是「填的内容不能丢」，
 * 所以这里逐字段验证编解码不丢东西。
 */
class DraftCodecTest {

    @Test
    fun `空值解出空草稿`() {
        assertEquals(ReportDraft(), DraftCodec.decode(null))
        assertEquals(ReportDraft(), DraftCodec.decode(""))
    }

    @Test
    fun `脏数据不会抛异常`() {
        assertEquals(ReportDraft(), DraftCodec.decode("这不是 json"))
        assertEquals(ReportDraft(), DraftCodec.decode("{"))
    }

    @Test
    fun `所有字段往返后原样保留`() {
        val draft = ReportDraft(
            timeRange = "2026.10.19-2026.10.25",
            title = "2026年10月第4周工作报告",
            titleManual = true,
            doneWorks = "第一件事\n第二件事",
            planWorks = "下周要做的事",
            records = listOf("记录一", "记录二", "记录三"),
            recordInput = "还没提交的字",
        )
        val restored = DraftCodec.decode(DraftCodec.encode(draft))
        assertEquals(draft, restored)
    }

    @Test
    fun `多行内容不丢换行`() {
        val draft = ReportDraft(
            doneWorks = "第一行\n第二行\n第三行",
            planWorks = "计划一\n计划二",
        )
        val restored = DraftCodec.decode(DraftCodec.encode(draft))
        assertTrue(restored.doneWorks.contains("\n"))
        assertEquals(3, restored.doneWorks.lines().size)
    }

    @Test
    fun `空记录列表往返后仍是空列表`() {
        val restored = DraftCodec.decode(DraftCodec.encode(ReportDraft()))
        assertEquals(emptyList<String>(), restored.records)
    }


    /**
     * v2.2.0 新增：周次与解压密码的临时设置也要能存住。
     *
     * 用户的诉求是「填的东西不能丢」，手动指定的周次和密码同样算。
     */
    @Test
    fun `周次与密码的临时设置也能存住`() {
        val draft = ReportDraft(
            timeRange = "2026.11.29-2026.12.05",
            weekRef = WeekRef(2026, 12, 1),
            weekManual = true,
            passwordOverride = "88888888",
            passwordMode = PasswordMode.CUSTOM,
        )
        val restored = DraftCodec.decode(DraftCodec.encode(draft))
        assertEquals(draft, restored)
    }

    /**
     * 老版本（v2.1.2）写出来的草稿，新版必须照样读得出来 ——
     * 升级 App 不能让用户填了一半的内容消失。
     */
    @Test
    fun `老版本写的草稿仍然能读出来`() {
        fun b64(s: String): String =
            Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))

        val old = listOf(
            "1",
            b64("2026.10.19-2026.10.25"),
            b64("2026年10月第4周工作报告"),
            "1",
            b64("做完的事"),
            b64("下周计划"),
            b64("没提交的"),
            "2",
            b64("记录一"),
            b64("记录二"),
        ).joinToString("\n")

        val d = DraftCodec.decode(old)
        assertEquals("2026.10.19-2026.10.25", d.timeRange)
        assertEquals("2026年10月第4周工作报告", d.title)
        assertEquals(listOf("记录一", "记录二"), d.records)
        assertFalse(d.weekManual)
        assertNull(d.weekRef)
        assertNull(d.passwordOverride)
        assertEquals(PasswordMode.DATE, d.passwordMode)
    }
}
