package com.workreport.app.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Date

/**
 * 导出落盘护栏（v2.2.0 beta5）。
 *
 * 真机事故（beta4）：用户点「确认生成」，界面提示「生成完成」，
 * 可「下载」目录里根本没有压缩包。
 *
 * 原因有两条：
 *  1) beta 版为了「和正式版并存、互不干扰」，跳过写系统「下载」目录
 *     （ReportExporter 里的 WR_BETA 特例）—— 文件只留在应用私有目录；
 *  2) 界面提示是写死的「已保存到系统下载目录」，不理会真实结果。
 *
 * 第 2 条比第 1 条更危险：**提示与事实不符**，用户会以为文件丢了。
 * 所以这里把两条一起钉死：
 *  - 导出器里不允许再出现任何 beta 特例（beta 与正式版行为必须完全一致）；
 *  - 界面提示必须依据 ExportResult.savedToDownloads 的真实结果；
 *  - 落盘的文件名必须与用户看到的一字不差。
 *
 * 沙箱里没有模拟器，界面与落盘只能靠「代码不许写错」来防。
 */
class ExportFileLandingTest {

    private val srcRoot: File = File("src/main/java/com/workreport/app")

    private fun read(rel: String): String = File(srcRoot, rel).readText()

    /** 去掉注释，只看真正会执行的代码 */
    private fun codeOnly(src: String): String =
        src.lines()
            .filterNot { it.trimStart().startsWith("//") }
            .filterNot { it.trimStart().startsWith("*") }
            .filterNot { it.trimStart().startsWith("/*") }
            .joinToString("\n")

    @Test
    fun `导出器里不允许再有 beta 特例`() {
        val code = codeOnly(read("export/ReportExporter.kt"))
        assertFalse(
            "beta 版必须和正式版一样写系统下载目录：跳过落盘就会出现「提示生成完成但找不到文件」",
            code.contains("WR_BETA"),
        )
        assertFalse(
            "导出器不该直接依赖 BuildConfig",
            code.contains("BuildConfig"),
        )
    }

    @Test
    fun `落盘用的文件名必须与用户看到的名字一字不差`() {
        val src = read("export/ReportExporter.kt")
        assertTrue(
            "写到用户看得见的目录时必须原样使用公司规定的 zipFileName",
            src.contains("saveOutside(target, zipFileName, storage)"),
        )
        assertTrue(
            "私有目录里的文件也必须用同一个 zipFileName",
            src.contains("targetFileFor(outputDir, now, zipFileName)"),
        )
    }

    @Test
    fun `界面提示必须依据真实落盘结果`() {
        val code = codeOnly(read("ui/home/HomeScreen.kt"))
        // v2.2.0 beta12：成功 Toast 与「要不要发邮件」的提问合并成了
        // 一个成功面板，但**依据真实落盘结果**这条一点没变。
        assertTrue(
            "生成成功面板必须按 savedToDownloads 分支",
            code.contains("if (result.savedToDownloads)"),
        )
        assertTrue(
            "生成成功面板必须存在",
            code.contains("GenerateSuccessDialog"),
        )
        assertFalse(
            "不许再出现写死的「已保存到下载目录」—— 必须跟着真实结果走",
            code.contains("已生成并保存到「下载」目录，文件名已复制"),
        )
    }

    @Test
    fun `落盘文件名与子目录规则`() {
        val name = "张三-2026年10月第3周工作报告.zip"
        val dir = File(System.getProperty("java.io.tmpdir"), "wr-landing-test")
        val file = ReportExporter.targetFileFor(dir, Date(1700000000000L), name)
        assertEquals("文件名必须一字不差", name, file.name)
        assertEquals(
            "每次生成落到独立子目录，避免同一周生成多次互相覆盖",
            "1700000000000",
            file.parentFile?.name,
        )
    }
}
