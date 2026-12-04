package com.workreport.app.util

import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 「12 分钟前」这样的人类可读时间（v2.2.0 beta12）。
 *
 * 纯计算，不依赖 Android，可在 JVM 单元测试里直接跑。
 */
object RelativeTime {

    /**
     * @param millis 目标时刻（毫秒）；<= 0 表示没有时间，返回空串
     * @param now 当前时刻（毫秒），默认取系统时间
     */
    fun text(millis: Long, now: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return ""
        val diff = now - millis
        if (diff < 0L) return "刚刚"
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 1L -> "刚刚"
            minutes < 60L -> "$minutes 分钟前"
            hours < 24L -> "$hours 小时前"
            days < 7L -> "$days 天前"
            else -> {
                val cal = Calendar.getInstance().apply { timeInMillis = millis }
                "%d月%d日 %02d:%02d".format(
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH),
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                )
            }
        }
    }
}
