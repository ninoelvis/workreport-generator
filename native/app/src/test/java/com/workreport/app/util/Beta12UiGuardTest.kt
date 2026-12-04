package com.workreport.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v2.2.0 beta12 那一轮（02 / 05 / 07 / 08 / 09 / 12 / 13）的界面护栏。
 *
 * 这七项是用户逐条挑出来的，每一条都钉一个断言，
 * 免得以后有人「顺手改回去」。
 */
class Beta12UiGuardTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    // ---------- 02：密码预览放大、置顶、居中高亮 ----------

    @Test
    fun `密码预览必须置顶且加大居中高亮`() {
        val src = read("ui/home/ReportInfoSection.kt")
        val previewAt = src.indexOf("将作为解压密码")
        val tabsAt = src.indexOf("ModeTab(")
        assertTrue("密码预览必须在弹层里", previewAt >= 0)
        assertTrue("模式切换要在密码预览**下面**（预览置顶）", tabsAt > previewAt)
        assertTrue("预览字号要够大（>= 24sp）", src.contains("fontSize = 28.sp"))
        assertTrue("预览要居中", src.contains("textAlign = TextAlign.Center"))
        assertTrue("预览要高亮（主色）", src.contains("color = MaterialTheme.colorScheme.primary"))
        assertFalse(
            "滚轮下面那条旧的小字密码要删掉（否则两处重复）",
            src.contains("\"密码 \" + preview"),
        )
    }

    // ---------- 05：空状态图标加大 ----------

    @Test
    fun `空状态图标必须够大`() {
        val src = read("ui/common/Components.kt")
        assertTrue("空状态图标底圈要 >= 72dp", src.contains(".size(76.dp)"))
        assertTrue("空状态图标本身要 >= 36dp", src.contains(".size(38.dp)"))
    }

    // ---------- 07：跨月周次说明（beta14 回退成原来的完整说明） ----------

    @Test
    fun `周次行必须能带说明小字`() {
        val ris = read("ui/home/ReportInfoSection.kt")
        assertTrue("ReportInfoCard 要有 weekNote 参数", ris.contains("weekNote: String? = null"))
        assertTrue("周次那一行要把 note 传下去", ris.contains("note = weekNote"))
        assertTrue("跨月说明的纯函数要有", ris.contains("fun weekRangeNote("))
        val home = read("ui/home/HomeScreen.kt")
        assertTrue("首页要算出这行说明", home.contains("weekRangeNote("))
        // beta14：说明文字**恢复成原来的完整版本**（含时间范围）——
        // beta13 误把用户说的「日期不要」当成了卡片里的这句，其实用户指的是弹层里的日期。
        val body = Regex("fun weekRangeNote\\([\\s\\S]*?\\n}")
            .find(ris)?.groupValues?.get(0) ?: ""
        assertTrue("要能定位到 weekRangeNote 的函数体", body.isNotEmpty())
        val code = body.lines()
            .filterNot { it.trimStart().startsWith("//") }
            .filterNot { it.trimStart().startsWith("*") }
            .joinToString("\n")
        assertTrue(
            "说明文字要把时间范围写全（beta14 回退）",
            code.contains("时间范围"),
        )
    }

    @Test
    fun `周次弹层里每行不再显示日期范围`() {
        val ris = read("ui/home/ReportInfoSection.kt")
        assertFalse(
            "弹层里每行右边的日期（11.01 - 11.07）用户不要了",
            ris.contains("range = option.rangeText"),
        )
        assertFalse(
            "WeekRow 不该再有 range 参数",
            Regex("private fun WeekRow\\([^)]*range").containsMatchIn(ris),
        )
    }

    // ---------- 08：生成成功面板 ----------

    @Test
    fun `生成成功面板要有密码复制和三个快捷操作`() {
        val src = read("ui/home/HomeScreen.kt")
        assertTrue("要有成功面板", src.contains("fun GenerateSuccessDialog("))
        assertTrue("密码要能复制", src.contains("MailHelper.copyToClipboard(context, result.password)"))
        assertTrue("快捷操作一：再生成一份", src.contains("再生成一份"))
        assertTrue("快捷操作二：打开下载目录", src.contains("打开下载目录"))
        assertTrue("快捷操作三：再发一次邮件", src.contains("再发一次邮件"))
        assertTrue(
            "第一次用的人要看到「发送到邮箱」（不是「再发一次」—— 明明一次都没发过）",
            src.contains("发送到邮箱"),
        )
        assertTrue("系统分享要摆在看得见的地方", src.contains("系统分享"))
        assertTrue(
            "发送必须是主按钮，不能和另外三个操作平级",
            src.contains("Button("),
        )
        assertTrue(
            "保存位置提示必须按真实结果显示",
            src.contains("if (result.savedToDownloads)"),
        )
    }

    // ---------- 09：草稿保存时刻 ----------

    @Test
    fun `草稿保存时刻不许改草稿结构`() {
        val store = read("data/local/SettingsStore.kt")
        assertTrue("要单独存一个时间戳的键", store.contains("KEY_DRAFT_SAVED_AT"))
        assertTrue("要暴露出来给界面用", store.contains("val draftSavedAt: StateFlow<Long>"))
        assertFalse(
            "ReportDraft 是红线（进配置备份），一个字段都不许加",
            read("data/local/ReportDraft.kt").contains("savedAt"),
        )
        val home = read("ui/home/HomeScreen.kt")
        assertTrue("首页要显示「上次编辑于 x 分钟前」", home.contains("RelativeTime.text(draftSavedAt)"))
    }

    // ---------- 12：大字号不截断 ----------

    @Test
    fun `关键说明文字不许被截成一行`() {
        val ris = read("ui/home/ReportInfoSection.kt")
        assertTrue(
            "周次说明（跨月那句）要允许两行",
            Regex("note,[\\s\\S]{0,400}?maxLines = 2").containsMatchIn(ris),
        )
        val comp = read("ui/common/Components.kt")
        assertTrue(
            "卡片标题旁的提示语要允许两行",
            Regex("text = hint,[\\s\\S]{0,400}?maxLines = 2").containsMatchIn(comp),
        )
        val debug = read("ui/debug/DebugPage.kt")
        assertTrue(
            "调试页按钮文字要允许两行",
            Regex("fontSize = 12\\.5\\.sp,[\\s\\S]{0,200}?maxLines = 2").containsMatchIn(debug),
        )
    }

    // ---------- 13：日志一键导出 ----------

    @Test
    fun `开发者页要能一键导出日志`() {
        val src = read("ui/debug/DebugPage.kt")
        assertTrue("要有「导出日志」按钮", src.contains("导出日志"))
        assertTrue("要有导出实现", src.contains("private fun exportDebugLog("))
        assertTrue("导出后要拉起系统分享", src.contains("ShareHelper.shareFile("))
    }
}
