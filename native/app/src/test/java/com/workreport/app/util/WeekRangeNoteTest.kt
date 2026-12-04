package com.workreport.app.util

import com.workreport.app.domain.model.WeekRef
import com.workreport.app.ui.home.weekRangeNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 跨月说明（v2.2.0 beta12）与相对时间（v2.2.0 beta12）的纯逻辑测试。
 */
class WeekRangeNoteTest {

    @Test
    fun `同月且周次月份一致时不显示说明`() {
        assertNull(
            "同月且周次对得上时不需要说明",
            weekRangeNote("2026.12.06-2026.12.12", "2026年12月第1周", WeekRef(2026, 12, 1)),
        )
    }

    @Test
    fun `跨月时要把说明写全（含时间范围）`() {
        val note = weekRangeNote(
            "2026.11.29-2026.12.05",
            "2026年11月第5周",
            WeekRef(2026, 11, 5),
        )
        assertTrue("跨月要给出说明", note != null)
        assertTrue("说明里要有文件名用的周次", note!!.contains("2026年11月第5周"))
        assertTrue("说明里要有真实的时间范围", note.contains("2026.11.29"))
        assertTrue("说明里要标出跨月", note.contains("跨月"))
    }

    @Test
    fun `周次月份与日期对不上时也要说明`() {
        val note = weekRangeNote(
            "2026.12.06-2026.12.12",
            "2027年1月第1周",
            WeekRef(2027, 1, 1),
        )
        assertTrue("月份不一致要给出说明", note != null)
        assertTrue("说明里要点明是月份不一致", note!!.contains("与周次月份不一致"))
    }

    @Test
    fun `相对时间的各种说法`() {
        val now = 1_700_000_000_000L
        assertEquals("", RelativeTime.text(0L, now))
        assertEquals("刚刚", RelativeTime.text(now, now))
        assertEquals("12 分钟前", RelativeTime.text(now - 12 * 60_000L, now))
        assertEquals("3 小时前", RelativeTime.text(now - 3 * 3_600_000L, now))
        assertEquals("2 天前", RelativeTime.text(now - 2 * 86_400_000L, now))
        val old = RelativeTime.text(now - 30 * 86_400_000L, now)
        assertTrue("超过一周要给出具体日期：$old", old.contains("月") && old.contains("日"))
    }
}
