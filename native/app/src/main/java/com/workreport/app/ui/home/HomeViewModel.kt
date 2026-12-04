package com.workreport.app.ui.home

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workreport.app.ServiceLocator
import com.workreport.app.data.local.ReportDraft
import com.workreport.app.data.local.ReportEntity
import com.workreport.app.data.local.SettingsStore
import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.domain.model.ShortcutSlot
import com.workreport.app.domain.model.ShortcutTemplate
import com.workreport.app.domain.model.WeekRef
import com.workreport.app.data.repository.ReportRepository
import com.workreport.app.domain.model.SensitiveWord
import com.workreport.app.util.DateUtils
import com.workreport.app.util.WeekOptions
import com.workreport.app.util.WeekRange
import com.workreport.app.util.MailApp
import com.workreport.app.util.MailHelper
import com.workreport.app.util.MaskAnchor
import com.workreport.app.util.MaskSection
import com.workreport.app.util.MaskSummary
import com.workreport.app.ui.reminder.ReminderReceiver
import com.workreport.app.util.NotificationPrompt
import com.workreport.app.util.PlanMerge
import com.workreport.app.util.RecordOrder
import com.workreport.app.util.WorkItemsTakeover
import com.workreport.app.util.SensitiveWordEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import java.io.File

/** 首页表单状态 */
data class HomeUiState(
    val userName: String = "",
    val timeRange: String = "",
    val title: String = "",
    val titleManual: Boolean = false,
    val doneWorks: String = "",
    val planWorks: String = "",
    val records: List<String> = emptyList(),
    val recordInput: String = "",
    /** 预览区：已格式化的三列文本 */
    val previewDone: String = "",
    val previewPlan: String = "",
    val previewTitle: String = "",
    val previewTimeRange: String = "",
    val weekLabel: String = "",
    val password: String = "",
    val fileName: String = "",
    /**
     * 当前生效的周次（年+月+第几周）。
     *
     * v2.2.0 起周次可以被手动指定：跨月的周默认算「11月第5周」，
     * 用户可以改成「12月第1周」，文件名与 Excel 标题的月份跟着一起改。
     *
     * ⚠️ v2.2.0 beta3：**周次与解压密码彻底解耦** ——
     *    周次只是「这一周叫什么名字」，只影响文件名年月周与 Excel 标题月份，
     *    **绝不影响解压密码**。密码只跟着「本周工作时间」走。
     */
    val weekRef: WeekRef? = null,
    /** 周次是否被用户手动指定过（手动模式下它就是用户给这周起的名字） */
    val weekManual: Boolean = false,
    /** 手动指定的解压密码；null = 跟随本周工作时间的周四 */
    val passwordOverride: String? = null,
    /** 密码输入模式：日期密码 / 自定义密码 */
    val passwordMode: PasswordMode = PasswordMode.DATE,
    /** 时间范围不是完整一周时（起始日不是周日），提示用户 */
    val partialWeek: Boolean = false,
    val generating: Boolean = false,
    /** 本次脱敏中被放行的**具体出现位置**（这些处保持原文不替换） */
    val maskExcluded: Set<MaskAnchor> = emptySet(),
    /** 本次脱敏命中的词与处数，用于「脱敏预览」面板 */
    val maskSummary: MaskSummary = MaskSummary(),
    /** 是否弹出「开启通知权限」的引导弹窗 */
    val showNotificationPermissionPrompt: Boolean = false,
    /** 上一份报告留下的「下周工作计划」，可一键填入本周已完成工作梳理 */
    val carriedPlan: String = "",
    /** 上一份报告的日期描述，用于提示条文案 */
    val carriedPlanSource: String = "",
    /** 最近一份历史报告（用于判断本周是否已生成、提取上周计划） */
    val latestReport: ReportEntity? = null,
    /** 一次性提示消息 */
    val message: String? = null,
)

class HomeViewModel(
    private val settings: SettingsStore,
    private val repository: ReportRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _records = MutableStateFlow<List<String>>(emptyList())

    /** 本机可用的邮件应用（首次生成时让用户选，之后记住） */
    /** 「工作记录」区的快捷模板 */
    val workShortcuts: StateFlow<List<ShortcutTemplate>> = settings.shortcuts(ShortcutSlot.WORK)

    /** 「下周工作计划」区的快捷模板 */
    val planShortcuts: StateFlow<List<ShortcutTemplate>> = settings.shortcuts(ShortcutSlot.PLAN)

    private val _mailApps = MutableStateFlow<List<MailApp>>(emptyList())
    val mailApps: StateFlow<List<MailApp>> = _mailApps.asStateFlow()

    /** 标题是否被用户手动改过（手动改过后不再被自动标题覆盖） */
    private var titleManual = false
    private var lastAutoTitle: String = ""

    init {
        // 恢复上次没填完的草稿 —— 用户中途退出 App 不该丢内容
        restoreDraft()
        // 历史页可能刚好送来了一批工作条目，在这里就放进「工作记录」
        applyPendingWorkItems()
        viewModelScope.launch {
            settings.userName.collect { name ->
                _state.value = _state.value.copy(userName = name)
                // 用户说的时序：填完姓名进入首页之后，才提示开启通知权限
                checkNotificationPermissionPrompt()
            }
        }
        viewModelScope.launch {
            combine(settings.sensitiveWords, settings.userName) { words, name -> words to name }
                .collect { (words, name) ->
                    _state.value = _state.value.copy(userName = name)
                    recompute(words)
                }
        }
        recompute(settings.sensitiveWords.value)

        viewModelScope.launch {
            _mailApps.value = withContext(Dispatchers.IO) {
                MailHelper.resolveMailApps(ServiceLocator.context)
            }
        }
        // 历史报告「编辑并回填」后，重新读一次草稿
        viewModelScope.launch {
            ServiceLocator.draftReload.collect {
                // 先把表单同步到草稿，再处理可能送来的工作条目
                // （顺序不能反：取回动作要基于首页当前状态来做）
                restoreDraft()
                applyPendingWorkItems()
            }
        }
        // 第一次进首页时，引导一下通知权限（用户点过就再也不打扰）
        checkNotificationPermissionPrompt()

        // 观察历史报告：用来判断「本周是否已生成」，以及提供上一份报告的下周计划
        viewModelScope.launch {
            repository.observeAll().collect { list ->
                _state.value = _state.value.copy(latestReport = list.firstOrNull())
            }
        }
    }

    // ---------------- 通知权限引导 ----------------

    /**
     * 判断要不要弹「开启通知权限」的引导。
     *
     * 条件（同时满足才弹）：
     *  1. Android 13（API 33）及以上 —— 低版本通知权限自动有，不用问；
     *  2. 系统里还没给通知权限；
     *  3. 用户**没有**对这个问题做过选择（点过「去开启」或「以后再说」就不再问）。
     */
    private fun checkNotificationPermissionPrompt() {
        val should = NotificationPrompt.shouldShow(
            sdkInt = Build.VERSION.SDK_INT,
            hasPermission = ReminderReceiver.hasNotificationPermission(ServiceLocator.context),
            handled = settings.notificationPromptHandled.value,
            userNameFilled = settings.userName.value.isNotBlank(),
        )
        if (!should) return
        if (_state.value.showNotificationPermissionPrompt) return
        _state.value = _state.value.copy(showNotificationPermissionPrompt = true)
    }

    /** 用户点了「以后再说」—— 记下来，不再打扰 */
    fun dismissNotificationPermissionPrompt() {
        settings.setNotificationPromptHandled(true)
        _state.value = _state.value.copy(showNotificationPermissionPrompt = false)
    }

    /** 系统权限弹窗的结果：无论给没给，都不再重复问 */
    fun onNotificationPermissionResult() {
        settings.setNotificationPromptHandled(true)
        _state.value = _state.value.copy(showNotificationPermissionPrompt = false)
    }

    /**
     * 把上一份报告的「下周工作计划」填入「本周已完成工作梳理」。
     *
     * 只作为**起点**：填进去之后完全可以改、可以删，避免把上周没做完的事
     * 变成这周凭空多出来的一条。
     */
    fun applyCarriedPlan() {
        val plan = _state.value.carriedPlan.trim()
        if (plan.isEmpty()) return
        val merged = PlanMerge.merge(_state.value.doneWorks, plan)
        _state.value = _state.value.copy(doneWorks = merged, carriedPlan = "")
        recompute(settings.sensitiveWords.value)
        persistDraft()
        showMessage("已把上周计划填入「本周已完成工作梳理」，可自行修改")
    }

    /**
     * 并入历史页送来的工作条目。
     *
     * 语义（用户定的）：点「取回下周计划」后
     *  1. **清空**「工作记录」和「周报内容」两块；
     *  2. 把那份报告的「下周计划」拆成一条一条，放进「工作记录」；
     *  3. 用户可以在「工作记录」里继续补这周新增的内容、调顺序；
     *  4. 点「汇总」才进「本周已完成工作梳理」。
     *
     * 搬运由首页自己完成 —— 基准就是首页当前的状态，
     * 不绕草稿（之前绕草稿导致「点了首页毫无变化」）。
     */
    private fun applyPendingWorkItems() {
        val items = ServiceLocator.takeWorkItems() ?: return
        if (items.isEmpty()) return
        // 清空「工作记录」和「周报内容」，再把取回的条目放进「工作记录」
        val taken = WorkItemsTakeover.apply(items)
        _records.value = taken.records
        _state.value = _state.value.copy(
            records = taken.records,
            doneWorks = taken.doneWorks,
            planWorks = taken.planWorks,
            recordInput = "",
        )
        recompute(settings.sensitiveWords.value)
        persistDraft()
        showMessage("已取回 ${items.size} 条到「工作记录」，可排序、增删后点「汇总」")
    }

    /** 忽略上一份报告留下的计划 */
    fun dismissCarriedPlan() {
        if (_state.value.carriedPlan.isEmpty()) return
        _state.value = _state.value.copy(carriedPlan = "")
    }

    // ---------------- 脱敏预览 ----------------

    /**
     * 切换某一处命中的放行状态。
     *
     * 粒度是**每一次出现**：同一句里两次「查询」是两条独立记录，
     * 可以只放行其中一处，另一处照常脱敏。
     *
     * 放行只影响**本次生成**，不会改动敏感词库 —— 永久删除某个词要去
     * 「我的 → 敏感词」里操作。
     */
    fun toggleMaskExclusion(anchor: MaskAnchor) {
        val current = _state.value.maskExcluded
        val next = if (anchor in current) current - anchor else current + anchor
        _state.value = _state.value.copy(maskExcluded = next)
        recompute(settings.sensitiveWords.value)
    }

    /** 全部还原：本次一处都不脱敏 */
    fun excludeAllMasking() {
        val all = _state.value.maskSummary.hits.map { it.anchor }.toSet()
        if (all.isEmpty()) return
        _state.value = _state.value.copy(maskExcluded = all)
        recompute(settings.sensitiveWords.value)
    }

    /** 恢复脱敏：清掉全部豁免 */
    fun restoreAllMasking() {
        if (_state.value.maskExcluded.isEmpty()) return
        _state.value = _state.value.copy(maskExcluded = emptySet())
        recompute(settings.sensitiveWords.value)
    }

    /**
     * 从草稿恢复首页内容。
     *
     * 首次打开时恢复上次没填完的内容；
     * 历史报告「编辑并回填」后也会再调一次。
     */
    private fun restoreDraft() {
        val draft = settings.draft.value
        val currentRange = DateUtils.currentWeekRangeText()
        _records.value = draft.records
        titleManual = draft.titleManual
        _state.value = _state.value.copy(
            userName = settings.userName.value,
            timeRange = draft.timeRange.ifEmpty { currentRange },
            // 标题没被手动改过的话，用自动标题，不恢复草稿里的旧标题
            title = if (draft.titleManual) draft.title else "",
            titleManual = draft.titleManual,
            doneWorks = draft.doneWorks,
            planWorks = draft.planWorks,
            records = draft.records,
            recordInput = draft.recordInput,
            // v2.2.0：恢复周次与密码的临时设置
            weekRef = draft.weekRef,
            // 草稿里「手动」但没有周次（老版本或异常情况）→ 当作自动模式。
            weekManual = draft.weekManual && draft.weekRef != null,
            passwordOverride = draft.passwordOverride,
            passwordMode = draft.passwordMode,
        )
        recompute(settings.sensitiveWords.value)
    }

    // ---------------- 输入 ----------------

    fun onUserNameChange(value: String) {
        _state.value = _state.value.copy(userName = value)
        settings.setUserName(value)
    }

    fun onTimeRangeChange(value: String) {
        _state.value = _state.value.copy(timeRange = value)
        settings.setLastTimeRange(value)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    // ---------------- 周次（v2.2.0）----------------

    /**
     * 手动指定周次。
     *
     * 改了之后：文件名里的年月周、Excel 标题的月份跟着变（格式都不变）。
     *
     * ⚠️ **解压密码一个字符都不变** —— 密码跟的是「本周工作时间」，
     *    不是周次。这条是 beta3 的核心，单元测试守着。
     */
    fun onWeekPick(ref: WeekRef) {
        val s = _state.value
        _state.value = s.copy(
            weekRef = ref,
            weekManual = true,
        )
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /** 撤销手动指定，周次回到按日期自动算 */
    fun onWeekManualReset() {
        val s = _state.value
        _state.value = s.copy(
            weekManual = false,
            weekRef = null,
        )
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /**
     * 日历选了某一整天 → 选中它所在的**那一整周**（周日 ~ 周六）。
     *
     * @param sunday 那一周的周日
     */
    fun onWeekRangePick(sunday: Date) {
        val range = WeekRange.rangeText(sunday)
        val s = _state.value
        if (s.timeRange == range) return
        _state.value = s.copy(timeRange = range)
        settings.setLastTimeRange(range)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /**
     * 「上一周 / 本周 / 下一周」—— 只挪**本周工作时间**。
     *
     *  - [delta] = -1 / 0 / +1
     *  - ±1：时间范围整体挪 7 天
     *  - 0：「本周」= 今天所在的那一周（与旧版行为一致）
     *
     * ⚠️ v2.2.0 beta3：**周次标签不动**。
     *    周次是用户给这周起的名字，手动指定过就一直是它；
     *    没指定过才跟着日期自动重算。
     *    （旧 beta 会把周次一起顺延，那正是「周次影响密码」的根源，已拿掉。）
     */
    fun shiftWeek(delta: Int) {
        val s = _state.value
        val parsed = DateUtils.parseDateRange(s.timeRange) ?: return
        val (start, end) = parsed

        val newRange = if (delta == 0) {
            DateUtils.currentWeekRangeText()
        } else {
            val days = 7 * delta
            "${DateUtils.fmtDate(addDays(start, days))}-${DateUtils.fmtDate(addDays(end, days))}"
        }
        if (newRange == s.timeRange) return

        _state.value = s.copy(timeRange = newRange)
        settings.setLastTimeRange(newRange)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    // ---------------- 解压密码（v2.2.0）----------------

    /**
     * 密码弹层「确定」：**日期模式**下提交一个具体日期。
     *
     * ⚠️ 提交的就是「用户选中的那一天」，不是自动默认值 ——
     *    如果它恰好等于默认值，[WeekOptions.effectivePasswordOverride]
     *    会在 [recompute] 里把它当成「没改过」，
     *    密码继续跟随本周工作时间（beta2 的「密码被锁死」就是这么来的）。
     */
    fun onPasswordDatePick(date: Date) {
        val s = _state.value
        _state.value = s.copy(
            passwordMode = PasswordMode.DATE,
            passwordOverride = DateUtils.fmtDate8(date),
        )
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /**
     * 密码弹层「确定」：**自定义模式**下提交一个字符串。
     *
     * 留空 = 回到默认（跟随本周工作时间的周四）。
     */
    fun onPasswordCustomPick(value: String) {
        val s = _state.value
        _state.value = s.copy(
            passwordMode = PasswordMode.CUSTOM,
            passwordOverride = value.trim().takeIf { it.isNotBlank() },
        )
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /** 切换密码输入模式（不清空已设的手动密码） */
    fun onPasswordModeChange(mode: PasswordMode) {
        val s = _state.value
        if (mode == s.passwordMode) return
        _state.value = s.copy(passwordMode = mode)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /** 手动改密码（清空则回到默认值） */
    fun onPasswordOverrideChange(value: String?) {
        val s = _state.value
        val trimmed = value?.trim()
        _state.value = s.copy(passwordOverride = trimmed?.takeIf { it.isNotBlank() })
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /** 恢复默认密码（本周工作时间的周四） */
    fun onPasswordReset() {
        val s = _state.value
        _state.value = s.copy(passwordMode = PasswordMode.DATE, passwordOverride = null)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    private fun addDays(date: Date, days: Int): Date = Calendar.getInstance().apply {
        time = date
        add(Calendar.DAY_OF_MONTH, days)
    }.time

    fun onTitleChange(value: String) {
        titleManual = true
        _state.value = _state.value.copy(title = value, titleManual = true)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    fun onDoneWorksChange(value: String) {
        _state.value = _state.value.copy(doneWorks = value)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    fun onPlanWorksChange(value: String) {
        _state.value = _state.value.copy(planWorks = value)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /** 清空「本周已完成工作梳理」 */
    fun clearDoneWorks() {
        if (_state.value.doneWorks.isEmpty()) return
        _state.value = _state.value.copy(doneWorks = "")
        recompute(settings.sensitiveWords.value)
        persistDraft()
        showMessage("已清空「本周已完成工作梳理」")
    }

    /** 清空「下周工作计划」 */
    fun clearPlanWorks() {
        if (_state.value.planWorks.isEmpty()) return
        _state.value = _state.value.copy(planWorks = "")
        recompute(settings.sensitiveWords.value)
        persistDraft()
        showMessage("已清空「下周工作计划」")
    }

    fun onRecordInputChange(value: String) {
        _state.value = _state.value.copy(recordInput = value)
        persistDraft()
    }

    // ---------------- 工作记录 ----------------

    fun addRecord() {
        val text = _state.value.recordInput.trim()
        if (text.isEmpty()) return
        _records.value = _records.value + text
        _state.value = _state.value.copy(recordInput = "", records = _records.value)
        persistDraft()
    }

    fun deleteRecord(index: Int) {
        if (index !in _records.value.indices) return
        _records.value = _records.value.toMutableList().also { it.removeAt(index) }
        _state.value = _state.value.copy(records = _records.value)
        persistDraft()
    }

    /**
     * 调整工作记录的顺序。
     *
     * 工作记录是「还没汇总」的内容，汇总之后顺序就固定在「本周已完成工作梳理」里了，
     * 所以排序只对未汇总的记录有意义。
     */
    fun moveRecord(from: Int, to: Int) {
        val list = _records.value
        if (from !in list.indices || to !in list.indices) return
        if (from == to) return
        val next = RecordOrder.move(list, from, to)
        _records.value = next
        _state.value = _state.value.copy(records = next)
        persistDraft()
    }

    /** 上移一条 */
    fun moveRecordUp(index: Int) = moveRecord(index, index - 1)

    /** 下移一条 */
    fun moveRecordDown(index: Int) = moveRecord(index, index + 1)

    /**
     * 快捷插入一条「工作记录」：直接进列表，不用再点「添加」。
     */
    fun insertWorkShortcut(text: String) {
        val body = text.trim()
        if (body.isEmpty()) return
        _records.value = _records.value + body
        _state.value = _state.value.copy(records = _records.value)
        persistDraft()
    }

    /**
     * 快捷插入「下周工作计划」：在已有内容后面追加一行，不覆盖原内容。
     */
    fun appendPlanShortcut(text: String) {
        val body = text.trim()
        if (body.isEmpty()) return
        val current = _state.value.planWorks
        val next = if (current.isBlank()) body else current.trimEnd() + "\n" + body
        _state.value = _state.value.copy(planWorks = next)
        recompute(settings.sensitiveWords.value)
        persistDraft()
    }

    /** 把工作记录汇总进「本周已完成工作梳理」 */
    fun summarizeRecords() {
        val records = _records.value
        if (records.isEmpty()) {
            showMessage("还没有工作记录")
            return
        }
        val merged = (listOf(_state.value.doneWorks.trim()) + records)
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        _state.value = _state.value.copy(doneWorks = merged)
        recompute(settings.sensitiveWords.value)
        persistDraft()
        showMessage("已汇总 ${records.size} 条记录")
    }

    // ---------------- 生成 ----------------

    fun generate(onResult: (GenerateOutcome) -> Unit) {
        val s = _state.value
        if (s.generating) return
        if (DateUtils.parseDateRange(s.timeRange) == null) {
            showMessage("请输入正确格式的工作时间（yyyy.MM.dd-yyyy.MM.dd）")
            return
        }
        _state.value = s.copy(generating = true)
        viewModelScope.launch {
            runCatching {
                repository.generate(
                    userName = s.userName,
                    title = s.title,
                    timeRangeText = s.timeRange,
                    doneWorks = s.doneWorks,
                    planWorks = s.planWorks,
                    sensitiveWords = settings.sensitiveWords.value,
                    excludedAnchors = s.maskExcluded,
                    // v2.2.0：把生效的周次与密码覆盖传下去，
                    // 保证「界面显示的」与「导出出来的」永远是同一个
                    //
                    // ⚠️ beta3：**只有手动指定过周次才传覆盖**。
                    //    没指定就传 null —— 让命名逻辑自己按旧版算法算，
                    //    这样默认路径的产物与 v2.1.2 逐字节一致（红线）。
                    weekOverride = if (s.weekManual) s.weekRef else null,
                    passwordOverride = s.passwordOverride,
                )
            }.onSuccess { result ->
                // 周报已经产出：把「工作记录」和「周报内容」清空，
                // 下次打开就是干净的一份，不用再手动删。
                // 姓名、工作时间、标题属于「设置」不是「内容」，保留着方便连续写。
                _records.value = emptyList()
                _state.value = _state.value.copy(
                    generating = false,
                    doneWorks = "",
                    planWorks = "",
                    records = emptyList(),
                    recordInput = "",
                )
                recompute(settings.sensitiveWords.value)
                settings.clearDraft()
                onResult(
                    GenerateOutcome.Success(
                        fileName = result.fileName,
                        password = result.password,
                        savedToDownloads = result.savedToDownloads,
                        file = result.file,
                        title = s.title,
                    ),
                )
            }.onFailure { e ->
                _state.value = _state.value.copy(generating = false)
                onResult(GenerateOutcome.Failure(e.message ?: "生成失败"))
            }
        }
    }

    fun showMessage(text: String?) {
        _state.value = _state.value.copy(message = text)
    }

    fun consumeMessage() {
        _state.value = _state.value.copy(message = null)
    }

    // ---------------- 内部 ----------------

    /**
     * 把当前表单状态写进草稿。
     *
     * 每一次输入都会调用，所以用户中途退出 App、接电话、被系统杀进程都不丢内容。
     */
    private fun persistDraft() {
        val s = _state.value
        settings.saveDraft(
            ReportDraft(
                timeRange = s.timeRange,
                title = s.title,
                titleManual = s.titleManual || titleManual,
                doneWorks = s.doneWorks,
                planWorks = s.planWorks,
                records = _records.value,
                recordInput = s.recordInput,
                // v2.2.0：周次与密码的临时设置也要暂存，中途退出别丢
                weekRef = s.weekRef,
                weekManual = s.weekManual,
                passwordOverride = s.passwordOverride,
                passwordMode = s.passwordMode,
            ),
        )
    }

    // ---------------- 内部：重算标题/周数/密码/预览 ----------------

    private fun recompute(sensitiveWords: List<SensitiveWord>) {
        val s = _state.value
        val parsed = DateUtils.parseDateRange(s.timeRange)
        if (parsed == null) {
            // 日期还没填好（或填错了）。
            //
            // ⚠️ 用户手动定过周次时**不能把周次弄丢** ——
            //    否则他改完日期回来，发现文件名里的年月周被重置了。
            //    所以手动模式下继续按那个周次显示文件名与默认密码。
            val keepWeek = if (s.weekManual) s.weekRef else null
            val keepLabel = keepWeek?.let { "${it.year}年${it.month}月第${it.weekNum}周" } ?: ""
            val keepName = s.userName.trim().ifEmpty { "姓名" }
            val keepEffective = WeekOptions.effectivePasswordOverride(s.passwordOverride, "", null, s.passwordMode)
            _state.value = s.copy(
                previewDone = "", previewPlan = "",
                weekLabel = keepLabel,
                password = keepEffective ?: "",
                fileName = if (keepLabel.isEmpty()) "" else "${keepName}-${keepLabel}工作报告.zip",
                weekRef = keepWeek,
                partialWeek = false,
                passwordOverride = keepEffective,
            )
            return
        }
        val sunday = parsed.first

        // ── 周次（v2.2.0）────────────────────────────────────────────
        // 手动指定过就沿用用户的；没指定过就按**旧版那套算法**自动算。
        //
        // ⚠️ 用旧算法（而不是自己另算一套）是红线要求：
        //    文件名里的「第 N 周」当年就是这么算的，
        //    换成别的算法会让导出的文件名跟 v2.1.2 对不上。
        val weekRef: WeekRef = if (s.weekManual && s.weekRef != null) {
            s.weekRef
        } else {
            // ⚠️ 用与旧版**逐字一致**的算法 ——
            //    这样导出的文件名跟 v2.1.2 一模一样（红线）。
            WeekOptions.weekRefOf(sunday)
        }
        val year = weekRef.year
        val month = weekRef.month
        val weekNum = weekRef.weekNum

        // 时间范围不是完整一周（起始日不是周日）→ 给用户一句提示
        val partialWeek = Calendar.getInstance().apply { time = sunday }
            .get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY

        // ── 解压密码（v2.2.0 beta3）────────────────────────────────────
        // 默认 = **本周工作时间的周四**（起始日 + 4 天）。
        //
        // ⚠️ 与已发布的 v2.1.2 规则**逐字一致**：
        //    起始日永远是周日，所以「第 4 天」必然就是这一周里的周四。
        //
        // ⚠️ **周次不再影响密码** —— 改周次只改文件名年月周与 Excel 标题月份。
        //    密码只跟着「本周工作时间」走，这是 beta3 的核心，单元测试守着。
        val autoPassword = DateUtils.fmtDate8(DateUtils.getThursday(sunday))
        // ⚠️ 只有「真的跟默认值不一样」才算用户手动改过。
        //    否则（比如用户只是打开看了一眼密码弹层，
        //    控件把原值回调了回来），
        //    密码会被锁死，改工作日期就不再影响它了。
        //
        //    规范化后的值会写回 state，界面显示与导出用的都是它 ——
        //    不会出现「界面显示一个密码、文件里是另一个密码」。
        val effectiveOverride = WeekOptions.effectivePasswordOverride(
            s.passwordOverride, autoPassword, sunday, s.passwordMode,
        )
        val password = effectiveOverride ?: autoPassword

        // 自动标题：与旧版一致 —— 用户手动改过就不再覆盖
        //
        // ⚠️ v2.2.0：年月取自**周次**而不是时间范围起始日 ——
        //    改了周次，Excel 标题的月份要跟着一起改。
        val autoTitle = "${year}年${month}月工作报告"
        val title = if (!titleManual || s.title == lastAutoTitle) autoTitle else s.title
        if (title != s.title) {
            _state.value = s.copy(title = title, titleManual = titleManual)
        }
        lastAutoTitle = autoTitle

        val engine = SensitiveWordEngine(sensitiveWords)
        val name = s.userName.trim().ifEmpty { "姓名" }
        val excluded = s.maskExcluded

        // 脱敏命中汇总：与预览、导出走的是同一套引擎与放行集合，
        // 所以面板里显示的「替换了 N 处」和实际导出内容永远一致。
        val doneSummary = engine.analyzeMultiline(s.doneWorks, excluded, MaskSection.DONE)
        val planSummary = engine.analyzeMultiline(s.planWorks, excluded, MaskSection.PLAN)
        val mergedSummary = MaskSummary(doneSummary.hits + planSummary.hits)

        // 上一份报告留下的「下周计划」：只有当本周还没生成过报告时才提示
        val latest = s.latestReport
        val sameWeekAsLatest = latest != null &&
            latest.year == year && latest.month == month && latest.weekNum == weekNum
        val carried = if (sameWeekAsLatest) "" else (latest?.planWorks ?: "").trim()
        val carriedSource = if (carried.isEmpty()) "" else
            "${latest!!.year}年${latest.month}月第${latest.weekNum}周"

        _state.value = _state.value.copy(
            previewTitle = title,
            previewTimeRange = s.timeRange.trim(),
            previewDone = SensitiveWordEngine.formatDoneWorks(s.doneWorks, engine, excluded),
            previewPlan = SensitiveWordEngine.formatPlanWorks(s.planWorks, engine, excluded),
            maskSummary = mergedSummary,
            carriedPlan = carried,
            carriedPlanSource = carriedSource,
            weekLabel = "${year}年${month}月第${weekNum}周",
            password = password,
            fileName = "${name}-${year}年${month}月第${weekNum}周工作报告.zip",
            weekRef = weekRef,
            weekManual = s.weekManual,
            partialWeek = partialWeek,
            // 规范化后的手动密码（等于默认值就当没改过）
            passwordOverride = effectiveOverride,
        )
    }

    companion object {
        fun factory(): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(
                        settings = ServiceLocator.settings,
                        repository = ServiceLocator.reportRepository,
                    ) as T
                }
            }
    }
}

/** 生成结果 */
sealed interface GenerateOutcome {
    data class Success(
        val fileName: String,
        val password: String,
        val savedToDownloads: Boolean,
        /** 生成的加密 ZIP 路径（用于拉起邮箱时作为附件） */
        val file: File,
        /** 报告标题（作为邮件主题） */
        val title: String,
    ) : GenerateOutcome

    data class Failure(val message: String) : GenerateOutcome
}
