package com.workreport.app.data.local

/**
 * 首页表单草稿。
 *
 * 用户填到一半可能被打断（接电话、切 App、锁屏），这时内容不能丢。
 * 所以每次输入都会写一份草稿到本机，下次打开自动恢复。
 *
 * **生成压缩包成功后草稿会被清掉** —— 那一周的周报已经产出，
 * 不需要再暂存；下次打开是干净的一份。
 *
 * 姓名不放这里：它已经由 [SettingsStore.setUserName] 单独长期保存。
 */
data class ReportDraft(
    /** 本周工作时间（yyyy.MM.dd-yyyy.MM.dd） */
    val timeRange: String = "",
    /** 报告标题 */
    val title: String = "",
    /** 标题是否被用户手动改过（手动改过就不再被自动标题覆盖） */
    val titleManual: Boolean = false,
    /** 本周已完成工作梳理 */
    val doneWorks: String = "",
    /** 下周工作计划 */
    val planWorks: String = "",
    /** 工作记录列表 */
    val records: List<String> = emptyList(),
    /** 「工作记录」输入框里还没提交的文字 */
    val recordInput: String = "",
    // ── v2.2.0：周次与解压密码的临时设置 ──
    /** 生效的周次（手动指定过就是用户的，否则按日期自动算） */
    val weekRef: com.workreport.app.domain.model.WeekRef? = null,
    /** 周次是否被手动指定过 */
    val weekManual: Boolean = false,
    /** 手动指定的解压密码；null = 用该周周四的日期 */
    val passwordOverride: String? = null,
    /** 密码输入模式 */
    val passwordMode: com.workreport.app.domain.model.PasswordMode =
        com.workreport.app.domain.model.PasswordMode.DATE,
) {
    companion object {
        /**
         * 用一份历史报告的内容生成草稿。
         *
         * 「本周已完成工作梳理」是多行文本，回填到首页时拆回「工作记录」列表 ——
         * 用户看到的就是熟悉的逐条记录，而不是一整块文本。
         */
        fun fromContent(
            title: String,
            timeRange: String,
            doneWorks: String,
            planWorks: String,
        ): ReportDraft = ReportDraft(
            timeRange = timeRange,
            title = title,
            // 有标题就当成用户手动设过的，别被自动标题覆盖
            titleManual = title.isNotEmpty(),
            doneWorks = doneWorks,
            planWorks = planWorks,
            records = doneWorks.split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
            recordInput = "",
        )
    }
}
