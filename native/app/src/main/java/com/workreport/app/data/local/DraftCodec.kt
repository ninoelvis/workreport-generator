package com.workreport.app.data.local

import java.util.Base64

/**
 * 草稿的编解码。
 *
 * 抽成纯函数（不依赖 Context、也不依赖 org.json），方便单测验证「存取往返不丢字段」。
 *
 * 格式：每行一个字段，值统一用 Base64 编码 —— 这样正文里的换行、
 * 冒号、换行符都不用担心，解析时按行切就行。
 */
object DraftCodec {

    private const val VERSION = "1"

    fun encode(draft: ReportDraft): String {
        val lines = mutableListOf<String>()
        lines += VERSION
        lines += b64(draft.timeRange)
        lines += b64(draft.title)
        lines += if (draft.titleManual) "1" else "0"
        lines += b64(draft.doneWorks)
        lines += b64(draft.planWorks)
        lines += b64(draft.recordInput)
        lines += draft.records.size.toString()
        draft.records.forEach { lines += b64(it) }
        // ── v2.2.0：周次与解压密码的临时设置 ──
        //
        // ⚠️ 追加在**最后**，老版本（v2.1.2 及以前）解码时只按行号取前面的字段，
        //    多出来的行会被忽略 —— 所以新旧草稿互相都能读，不会互相弄坏。
        lines += if (draft.weekManual) "1" else "0"
        lines += b64(encodeWeekRef(draft.weekRef))
        // ⚠️ 这两行是 beta2 的「周次锚点」，beta3 已经不用了
        //    （周次与工作日期彻底解耦，不再需要锚点）。
        //    **位置必须留着**，否则老草稿的字段会整体错位 —— 写空串即可。
        lines += ""
        lines += ""
        lines += b64(draft.passwordOverride ?: "")
        lines += b64(draft.passwordMode.name)
        return lines.joinToString("\n")
    }

    /** 周次三元组 → "年.月.第N周"（人能看懂，也不会跟别的字段撞） */
    private fun encodeWeekRef(ref: com.workreport.app.domain.model.WeekRef?): String =
        if (ref == null) "" else "${ref.year}.${ref.month}.${ref.weekNum}"

    /** 解不出就返回 null（脏数据不该让 App 起不来） */
    private fun decodeWeekRef(raw: String?): com.workreport.app.domain.model.WeekRef? {
        if (raw.isNullOrEmpty()) return null
        val parts = raw.split(".")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val w = parts[2].toIntOrNull() ?: return null
        if (y <= 0 || m !in 1..12 || w <= 0) return null
        return com.workreport.app.domain.model.WeekRef(y, m, w)
    }

    /** 解不出来就返回空草稿，绝不抛异常（脏数据不该让 App 起不来） */
    fun decode(raw: String?): ReportDraft {
        if (raw.isNullOrEmpty()) return ReportDraft()
        return try {
            val lines = raw.split("\n")
            if (lines.isEmpty() || lines[0] != VERSION) return ReportDraft()
            val timeRange = unb64(lines.getOrNull(1))
            val title = unb64(lines.getOrNull(2))
            val titleManual = lines.getOrNull(3) == "1"
            val doneWorks = unb64(lines.getOrNull(4))
            val planWorks = unb64(lines.getOrNull(5))
            val recordInput = unb64(lines.getOrNull(6))
            val count = lines.getOrNull(7)?.toIntOrNull() ?: 0
            val records = mutableListOf<String>()
            for (i in 0 until count) {
                val item = unb64(lines.getOrNull(8 + i))
                if (item.isNotEmpty()) records.add(item)
            }
            val tail = 8 + count
            val weekManual = lines.getOrNull(tail) == "1"
            val weekRef = decodeWeekRef(unb64(lines.getOrNull(tail + 1)))
            // tail+2 / tail+3 是 beta2 的「周次锚点」，beta3 已废弃（读出来直接丢）
            val passwordOverride = unb64(lines.getOrNull(tail + 4)).takeIf { it.isNotEmpty() }
            val passwordMode = runCatching {
                com.workreport.app.domain.model.PasswordMode.valueOf(
                    unb64(lines.getOrNull(tail + 5)).ifEmpty { "DATE" }
                )
            }.getOrDefault(com.workreport.app.domain.model.PasswordMode.DATE)
            ReportDraft(
                timeRange = timeRange,
                title = title,
                titleManual = titleManual,
                doneWorks = doneWorks,
                planWorks = planWorks,
                records = records,
                recordInput = recordInput,
                // ── v2.2.0：周次与密码的临时设置 ──
                weekRef = weekRef,
                weekManual = weekManual && weekRef != null,
                passwordOverride = passwordOverride,
                passwordMode = passwordMode,
            )
        } catch (e: Exception) {
            ReportDraft()
        }
    }

    private fun b64(value: String): String =
        if (value.isEmpty()) "" else Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun unb64(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        return try {
            String(Base64.getDecoder().decode(value), Charsets.UTF_8)
        } catch (e: Exception) {
            ""
        }
    }
}
