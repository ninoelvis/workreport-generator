package com.workreport.app.util

import com.workreport.app.data.local.ConfigCodec
import com.workreport.app.data.local.ConfigSnapshot
import com.workreport.app.data.local.DraftCodec
import com.workreport.app.data.local.ReportDraft
import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.domain.model.SensitiveWord
import com.workreport.app.domain.model.ShortcutTemplate
import com.workreport.app.domain.model.WeekRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

/**
 * 覆盖安装兼容对拍（v2.2.0 正式版）。
 *
 * 用户的硬要求：正式版 v2.2.0 覆盖安装手机上已装的 v2.1.2 之后，**原有数据不能出任何异常**。
 *
 * 做法：把 v2.1.2 的编解码实现原样抄一份到测试里当「参照物」，然后双向对拍 ——
 *  · 老版本写的草稿 → 新版读，字段必须一模一样；
 *  · 新版写的草稿 → 老版本读（老版本只按行号取前 8+N 行，后面多出来的行会被忽略）；
 *  · 老版本导出的配置备份 → 新版能恢复；
 *  · 新版导出的配置备份 → 老版本也能恢复（万一用户先装新再退回旧）。
 *
 * 另外用源码扫描钉死两件事：Room 数据库版本号不变、SharedPreferences 的键名不变 ——
 * 这两个只要动了，升级安装后旧数据就会「读不出来」。
 */
class UpgradeCompatTest {

    // ── v2.1.2 的草稿编解码，原样抄过来当参照物 ──

    private object V212DraftCodec {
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
            return lines.joinToString("\n")
        }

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
                ReportDraft(
                    timeRange = timeRange,
                    title = title,
                    titleManual = titleManual,
                    doneWorks = doneWorks,
                    planWorks = planWorks,
                    records = records,
                    recordInput = recordInput,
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

    // ── v2.1.2 的配置备份编解码，原样抄过来当参照物 ──

    private object V212ConfigCodec {
        private const val VERSION = "workreport-config-v1"

        fun encode(snapshot: ConfigSnapshot): String {
            val sb = StringBuilder()
            sb.append(VERSION).append('\n')
            sb.append("name").append('\t').append(b64(snapshot.userName)).append('\n')
            sb.append("theme").append('\t').append(snapshot.themeMode).append('\n')
            sb.append("mail").append('\t').append(b64(snapshot.preferredMailPackage)).append('\n')
            sb.append("autosend").append('\t').append(snapshot.autoSendMail).append('\n')
            sb.append("reminden").append('\t').append(snapshot.reminderEnabled).append('\n')
            sb.append("remindwd").append('\t').append(snapshot.reminderWeekdays.sorted().joinToString(",")).append('\n')
            snapshot.sensitiveWords.forEachIndexed { i, w ->
                sb.append("sw").append('\t').append(i)
                    .append('\t').append(b64(w.word))
                    .append('\t').append(b64(w.pinyin))
                    .append('\t').append(w.auto)
                    .append('\n')
            }
            snapshot.workShortcuts.forEachIndexed { i, t ->
                sb.append("sww").append('\t').append(i)
                    .append('\t').append(b64(t.id))
                    .append('\t').append(b64(t.text))
                    .append('\n')
            }
            snapshot.planShortcuts.forEachIndexed { i, t ->
                sb.append("swp").append('\t').append(i)
                    .append('\t').append(b64(t.id))
                    .append('\t').append(b64(t.text))
                    .append('\n')
            }
            sb.append("draft").append('\t').append(b64(V212DraftCodec.encode(snapshot.draft))).append('\n')
            return sb.toString()
        }

        fun decode(raw: String?): ConfigSnapshot? {
            if (raw.isNullOrBlank()) return null
            val lines = raw.lines().filter { it.isNotBlank() }
            if (lines.isEmpty() || !lines[0].startsWith(VERSION)) return null

            var name = ""
            var theme = "system"
            var mail = ""
            var autoSend = false
            var remindEnabled = false
            var remindDays = emptySet<Int>()
            val words = mutableListOf<SensitiveWord>()
            val workTemplates = mutableListOf<ShortcutTemplate>()
            val planTemplates = mutableListOf<ShortcutTemplate>()
            var draft = ReportDraft()

            for (line in lines.drop(1)) {
                val parts = line.split('\t')
                when (parts[0]) {
                    "name" -> name = unb64(parts.getOrNull(1))
                    "theme" -> theme = parts.getOrNull(1) ?: "system"
                    "mail" -> mail = unb64(parts.getOrNull(1))
                    "autosend" -> autoSend = parts.getOrNull(1) == "true"
                    "reminden" -> remindEnabled = parts.getOrNull(1) == "true"
                    "remindwd" -> remindDays = parts.getOrNull(1)
                        .orEmpty()
                        .split(',')
                        .mapNotNull { it.trim().toIntOrNull() }
                        .filter { it in 1..7 }
                        .toSet()
                    "sw" -> {
                        val w = unb64(parts.getOrNull(2))
                        if (w.isNotEmpty()) {
                            words += SensitiveWord(
                                word = w,
                                pinyin = unb64(parts.getOrNull(3)),
                                auto = parts.getOrNull(4) != "false",
                            )
                        }
                    }
                    "sww" -> {
                        val text = unb64(parts.getOrNull(3))
                        if (text.isNotEmpty()) {
                            workTemplates += ShortcutTemplate(id = unb64(parts.getOrNull(2)), text = text)
                        }
                    }
                    "swp" -> {
                        val text = unb64(parts.getOrNull(3))
                        if (text.isNotEmpty()) {
                            planTemplates += ShortcutTemplate(id = unb64(parts.getOrNull(2)), text = text)
                        }
                    }
                    "draft" -> {
                        val encoded = unb64(parts.getOrNull(1))
                        if (encoded.isNotEmpty()) draft = V212DraftCodec.decode(encoded)
                    }
                }
            }

            return ConfigSnapshot(
                userName = name,
                themeMode = theme,
                sensitiveWords = words,
                workShortcuts = workTemplates,
                planShortcuts = planTemplates,
                preferredMailPackage = mail,
                autoSendMail = autoSend,
                reminderEnabled = remindEnabled,
                reminderWeekdays = remindDays,
                draft = draft,
            )
        }

        private fun b64(value: String): String =
            if (value.isEmpty()) "" else Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

        private fun unb64(value: String?): String {
            if (value.isNullOrEmpty()) return ""
            return runCatching {
                String(Base64.getDecoder().decode(value), Charsets.UTF_8)
            }.getOrDefault("")
        }
    }

    private val oldDraft = ReportDraft(
        timeRange = "2026.11.29-2026.12.05",
        title = "2026年11月第5周工作报告",
        titleManual = true,
        doneWorks = "第一行\n第二行",
        planWorks = "计划一\n计划二",
        records = listOf("记录一", "记录二", "记录三"),
        recordInput = "还没提交的字",
    )

    private val snapshot = ConfigSnapshot(
        userName = "张三",
        themeMode = "dark",
        sensitiveWords = listOf(SensitiveWord(word = "纪委", pinyin = "ji wei", auto = true)),
        workShortcuts = listOf(ShortcutTemplate(id = "w1", text = "本周完成接口联调")),
        planShortcuts = listOf(ShortcutTemplate(id = "p1", text = "下周上线灰度")),
        preferredMailPackage = "com.tencent.mobileqq",
        autoSendMail = true,
        reminderEnabled = true,
        reminderWeekdays = setOf(5, 6),
        draft = oldDraft,
    )

    @Test
    fun `老版本写出来的草稿新版读得一模一样`() {
        val now = DraftCodec.decode(V212DraftCodec.encode(oldDraft))
        assertEquals(oldDraft.timeRange, now.timeRange)
        assertEquals(oldDraft.title, now.title)
        assertEquals(oldDraft.titleManual, now.titleManual)
        assertEquals(oldDraft.doneWorks, now.doneWorks)
        assertEquals(oldDraft.planWorks, now.planWorks)
        assertEquals(oldDraft.records, now.records)
        assertEquals(oldDraft.recordInput, now.recordInput)
        // 新增的周次与密码字段回到默认值，不会凭空多出东西
        assertNull(now.weekRef)
        assertFalse(now.weekManual)
        assertNull(now.passwordOverride)
        assertEquals(PasswordMode.DATE, now.passwordMode)
    }

    @Test
    fun `新版写出来的草稿老版本也读得对`() {
        val rich = oldDraft.copy(
            weekRef = WeekRef(2026, 12, 1),
            weekManual = true,
            passwordOverride = "88888888",
            passwordMode = PasswordMode.CUSTOM,
        )
        val old = V212DraftCodec.decode(DraftCodec.encode(rich))
        assertEquals(oldDraft.timeRange, old.timeRange)
        assertEquals(oldDraft.title, old.title)
        assertTrue(old.titleManual)
        assertEquals(oldDraft.doneWorks, old.doneWorks)
        assertEquals(oldDraft.planWorks, old.planWorks)
        assertEquals(oldDraft.records, old.records)
        assertEquals(oldDraft.recordInput, old.recordInput)
    }

    @Test
    fun `老版本导出的配置备份新版能恢复`() {
        val now = ConfigCodec.decode(V212ConfigCodec.encode(snapshot))
        assertNotNull("老版本的配置备份必须能读出来", now)
        assertEquals("张三", now!!.userName)
        assertEquals("dark", now.themeMode)
        assertEquals("com.tencent.mobileqq", now.preferredMailPackage)
        assertTrue(now.autoSendMail)
        assertTrue(now.reminderEnabled)
        assertEquals(setOf(5, 6), now.reminderWeekdays)
        assertEquals(1, now.sensitiveWords.size)
        assertEquals("纪委", now.sensitiveWords[0].word)
        assertEquals("ji wei", now.sensitiveWords[0].pinyin)
        assertTrue(now.sensitiveWords[0].auto)
        assertEquals(1, now.workShortcuts.size)
        assertEquals("本周完成接口联调", now.workShortcuts[0].text)
        assertEquals(1, now.planShortcuts.size)
        assertEquals("下周上线灰度", now.planShortcuts[0].text)
        assertEquals(oldDraft.timeRange, now.draft.timeRange)
        assertEquals(oldDraft.records, now.draft.records)
    }

    @Test
    fun `新版导出的配置备份老版本也能恢复`() {
        val rich = snapshot.copy(
            draft = oldDraft.copy(
                weekRef = WeekRef(2026, 12, 1),
                weekManual = true,
                passwordOverride = "88888888",
                passwordMode = PasswordMode.CUSTOM,
            )
        )
        val old = V212ConfigCodec.decode(ConfigCodec.encode(rich))
        assertNotNull("新版的配置备份老版本也要能读", old)
        assertEquals("张三", old!!.userName)
        assertEquals("dark", old.themeMode)
        assertEquals("com.tencent.mobileqq", old.preferredMailPackage)
        assertTrue(old.autoSendMail)
        assertTrue(old.reminderEnabled)
        assertEquals(setOf(5, 6), old.reminderWeekdays)
        assertEquals(1, old.sensitiveWords.size)
        assertEquals(1, old.workShortcuts.size)
        assertEquals(1, old.planShortcuts.size)
        assertEquals(oldDraft.timeRange, old.draft.timeRange)
        assertEquals(oldDraft.records, old.draft.records)
    }

    @Test
    fun `数据库版本号没变历史报告不会被升级冲掉`() {
        val src = File("src/main/java/com/workreport/app/data/local/ReportDatabase.kt").readText()
        assertTrue("Room 数据库版本号必须仍是 3", src.contains("version = 3"))
        assertTrue("数据库文件名不能改", src.contains("workreport.db"))
    }

    @Test
    fun `偏好键名没变设置项升级后都还在`() {
        val src = File("src/main/java/com/workreport/app/data/local/SettingsStore.kt").readText()
        listOf(
            "user_name",
            "theme_mode",
            "sensitive_words",
            "preferred_mail_package",
            "report_draft",
            "last_time_range",
            "intro_shown",
            "notification_prompt_handled",
            "auto_send_mail",
            "reminder_enabled",
            "reminder_weekdays",
        ).forEach { key ->
            assertTrue("偏好键 $key 不能改名或删掉", src.contains("\"" + key + "\""))
        }
        assertTrue("偏好文件名不能改", src.contains("workreport_settings"))
    }
}
