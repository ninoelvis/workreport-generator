@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.workreport.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import android.Manifest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.workreport.app.R
import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.ServiceLocator
import com.workreport.app.ui.CAPSULE_SPACE
import com.workreport.app.ui.common.FieldLabel
import com.workreport.app.ui.common.FullscreenPreview
import com.workreport.app.ui.common.InfoStatRow
import com.workreport.app.ui.common.LabeledField
import com.workreport.app.util.DateUtils
import com.workreport.app.util.WeekRange
import com.workreport.app.ui.common.AppTopBar
import com.workreport.app.ui.common.CarryOverBanner
import com.workreport.app.ui.common.DevFlags
import com.workreport.app.ui.common.MaskPanel
import com.workreport.app.ui.common.PreviewTable
import com.workreport.app.ui.common.SectionCard
import com.workreport.app.ui.common.ShortcutChips
import com.workreport.app.util.MailApp
import com.workreport.app.util.MailHelper
import com.workreport.app.util.RelativeTime
import com.workreport.app.util.ShareHelper
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import java.time.LocalDate

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory()),
    /** 跳到「我的 → 快捷记录模板」配置 */
    onOpenShortcuts: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mailApps by viewModel.mailApps.collectAsStateWithLifecycle()
    val workShortcuts by viewModel.workShortcuts.collectAsStateWithLifecycle()
    // 用户自选的「周报存放目录」（没选过就是系统「下载」目录）
    val storageName by remember {
        ServiceLocator.storageLocation.displayNameFlow
    }.collectAsStateWithLifecycle()
    val planShortcuts by viewModel.planShortcuts.collectAsStateWithLifecycle()
    var errorDialog by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val settings = ServiceLocator.settings
    val preferredMailPackage by settings.preferredMailPackage.collectAsStateWithLifecycle()
    // v2.2.0 beta12：草稿最后一次保存的时刻（0 = 还没存过）
    val draftSavedAt by settings.draftSavedAt.collectAsStateWithLifecycle()

    /** 生成成功后待发送的邮件（等待用户首次选择邮箱应用） */
    var pendingMail by remember { mutableStateOf<GenerateOutcome.Success?>(null) }
    var showMailPicker by remember { mutableStateOf(false) }

    /** 第一步：确认是否生成 */
    var confirmGenerate by remember { mutableStateOf(false) }
    /**
     * 生成成功面板（v2.2.0 beta12）。
     *
     * 取代原来的「Toast + 要不要发邮件的提问」两步：
     * 一次把「文件去哪了 / 解压密码是多少 / 接下来还能干什么」说清楚。
     */
    var successResult by remember { mutableStateOf<GenerateOutcome.Success?>(null) }
    /** 第二步弹窗里的「以后都这样做」勾选框 */
    var rememberChoice by remember { mutableStateOf(false) }
    /** 清空「本周已完成工作梳理」的二次确认 */
    var confirmClearDone by remember { mutableStateOf(false) }
    /** 清空「下周工作计划」的二次确认 */
    var confirmClearPlan by remember { mutableStateOf(false) }
    /** 预览区是否全屏放大 */
    var showFullscreenPreview by remember { mutableStateOf(false) }
    /** 周次选择弹层（v2.2.0） */
    var showWeekSheet by remember { mutableStateOf(false) }
    /** 本周工作时间的日历弹层（v2.2.0 beta3） */
    var showCalendarSheet by remember { mutableStateOf(false) }
    /** 解压密码弹层（v2.2.0） */
    var showPasswordSheet by remember { mutableStateOf(false) }
    val autoSendMail by settings.autoSendMail.collectAsStateWithLifecycle()

    LaunchedEffect(state.message) {
        state.message?.let {
            errorDialog = it
            viewModel.consumeMessage()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        // ⚠️ 千万不要在这里加 imeNestedScroll()：
        //   它会把「滑到底后剩余的滚动量」交给输入法去唤起键盘，
        //   于是列表滑到底一松手，输入法就自己弹出来了（v1.4.2 的 bug）。
        //   输入框不会被键盘遮住，因为 AppRoot 已经把整个内容区压到键盘上沿了。
        // 键盘避让统一由 AppRoot 处理（max(导航栏高度, 输入法高度)），
        // 这里绝不能再叠 imePadding()，否则键盘上方会多出一条空白带。
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            // 底部留出悬浮玻璃胶囊的高度：内容从胶囊下面穿过，才有「玻璃」的效果
            start = 14.dp, end = 14.dp, top = 0.dp, bottom = 24.dp + CAPSULE_SPACE,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            AppTopBar(
                title = "工作报告生成器",
            )
        }

        // 上一份报告留下的「下周计划」提示条：只提示，不自动填
        if (state.carriedPlan.isNotEmpty()) {
            item {
                CarryOverBanner(
                    sourceLabel = state.carriedPlanSource,
                    onApply = viewModel::applyCarriedPlan,
                    onDismiss = viewModel::dismissCarriedPlan,
                )
            }
        }

        item {
            // v2.2.0：周次与解压密码可手动调整（点右侧进弹层）
            ReportInfoCard(
                weekLabel = state.weekLabel.ifEmpty { "-" },
                // v2.2.0 beta12：跨月（或周次月份与日期对不上）时补一行说明
                weekNote = remember(state.timeRange, state.weekLabel, state.weekRef) {
                    weekRangeNote(state.timeRange, state.weekLabel, state.weekRef)
                },
                password = state.password.ifEmpty { "-" },
                // state.passwordOverride 在 ViewModel 里已经规范化过：
                // 「等于默认值」的一律当没改过，所以这里直接看非空即可。
                passwordEdited = state.passwordOverride != null,
                fileName = state.fileName.ifEmpty { "-" },
                // ⚠️ 开发者开关：强制显示「工作时间不完整」告警（用来检查告警位置与文案）。
                partialWeek = state.partialWeek || DevFlags.forcePartialWeekWarning,
                onWeekClick = { showWeekSheet = true },
                onPasswordClick = { showPasswordSheet = true },
            )
        }

        item {
            SectionCard(title = "填写周报", icon = R.drawable.ic_edit, hint = "填写本周工作内容") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // v2.2.0 beta12：草稿状态做成**可见**的 ——
                    // 小绿点 + 「上次编辑于 x 分钟前」，用户知道内容确实存下来了。
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF00B42A)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (draftSavedAt > 0L) {
                                "草稿已自动保存 · 上次编辑于 " + RelativeTime.text(draftSavedAt)
                            } else {
                                "草稿已自动保存"
                            },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "退出应用后可继续编辑；生成压缩包后自动清除。",
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LabeledField(
                        label = "姓名",
                        labelIcon = R.drawable.ic_user,
                        value = state.userName,
                        onValueChange = viewModel::onUserNameChange,
                        placeholder = "首次填写后自动保存，可随时修改",
                    )
                    // v2.2.0 beta3：「本周工作时间」改成**日历**。
                    //
                    // 范围永远是一整周（周日 ~ 周六），点任意一天就选中那一周，
                    // 不再手打日期 —— 手打很容易打成「起始日不是周日」的半截周。
                    //
                    // 显示的就是写进 Excel A3 的那一串，格式一个字都不差。
                    RangeField(
                        label = "本周工作时间",
                        labelIcon = R.drawable.ic_calendar,
                        value = state.timeRange,
                        onClick = { showCalendarSheet = true },
                    )
                    // 快捷选择：上一周 / 本周 / 下一周
                    //
                    // ⚠️ 只挪**工作日期**（±7 天），周次标签不动 ——
                    //    周次是用户给这周起的名字，不该被快捷键偷偷改掉。
                    WeekNavRow(
                        onShift = { viewModel.shiftWeek(it) },
                    )
                    LabeledField(
                        label = "报告标题",
                        labelIcon = R.drawable.ic_tag,
                        value = state.title,
                        onValueChange = viewModel::onTitleChange,
                        placeholder = "默认按年月自动生成，可手动修改",
                    )
                }
            }
        }

        item {
            SectionCard(
                title = "工作记录",
                icon = R.drawable.ic_clipboard,
                hint = "做完一项随手记一条，上报前统一汇总",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            LabeledField(
                                label = "本次完成的工作内容",
                                value = state.recordInput,
                                onValueChange = viewModel::onRecordInputChange,
                                placeholder = "输入内容后点右侧按钮添加",
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.addRecord() },
                            modifier = Modifier.padding(top = 22.dp),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 12.dp, vertical = 8.dp,
                            ),
                        ) {
                            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("添加", fontSize = 12.sp)
                        }
                    }

                    ShortcutChips(
                        templates = workShortcuts,
                        onPick = { viewModel.insertWorkShortcut(it.text) },
                        onManage = onOpenShortcuts,
                        hint = "点一下就把这条内容加进下面的记录列表。",
                    )

                    if (state.records.isEmpty()) {
                        Text(
                            "还没有记录",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.records.forEachIndexed { index, record ->
                            RecordRow(
                                index = index + 1,
                                text = record,
                                canMoveUp = index > 0,
                                canMoveDown = index < state.records.size - 1,
                                onMoveUp = { viewModel.moveRecordUp(index) },
                                onMoveDown = { viewModel.moveRecordDown(index) },
                                onDelete = { viewModel.deleteRecord(index) },
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.summarizeRecords() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_merge),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("汇总到「本周已完成工作梳理」", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "周报内容", icon = R.drawable.ic_note, hint = "支持多行，每行一条") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    LabeledField(
                        label = "本周已完成工作梳理",
                        value = state.doneWorks,
                        onValueChange = viewModel::onDoneWorksChange,
                        placeholder = "",
                        singleLine = false,
                        minLines = 5,
                        trailingIcon = {
                            if (state.doneWorks.isNotEmpty()) {
                                IconButton(onClick = { confirmClearDone = true }) {
                                    Icon(painterResource(R.drawable.ic_close),
                                        contentDescription = "清空本周已完成工作梳理",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        },
                    )
                    LabeledField(
                        label = "下周工作计划",
                        value = state.planWorks,
                        onValueChange = viewModel::onPlanWorksChange,
                        placeholder = "",
                        singleLine = false,
                        minLines = 4,
                        trailingIcon = {
                            if (state.planWorks.isNotEmpty()) {
                                IconButton(onClick = { confirmClearPlan = true }) {
                                    Icon(painterResource(R.drawable.ic_close),
                                        contentDescription = "清空下周工作计划",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        },
                    )

                    ShortcutChips(
                        templates = planShortcuts,
                        onPick = { viewModel.appendPlanShortcut(it.text) },
                        onManage = onOpenShortcuts,
                        hint = "点一下就在上面追加一行，不会覆盖已写的内容。",
                    )
                }
            }
        }

        item {
            SectionCard(
                title = "预览区",
                icon = R.drawable.ic_eye,
                hint = "最终 Excel 效果",
                trailing = {
                    TextButton(
                        onClick = { showFullscreenPreview = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_fullscreen),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("放大查看", fontSize = 12.sp)
                    }
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreviewTable(
                        title = state.previewTitle,
                        timeRange = state.previewTimeRange,
                        doneWorks = state.previewDone,
                        planWorks = state.previewPlan,
                    )
                    MaskPanel(
                        summary = state.maskSummary,
                        excluded = state.maskExcluded,
                        onToggleHit = viewModel::toggleMaskExclusion,
                        onExcludeAll = viewModel::excludeAllMasking,
                        onRestoreAll = viewModel::restoreAllMasking,
                    )
                }
            }
        }

        item {
            Button(
                onClick = { confirmGenerate = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                enabled = !state.generating,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (state.generating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("生成中…", fontSize = 14.sp)
                } else {
                    Icon(painterResource(R.drawable.ic_send), contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("生成加密 ZIP 下载", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    // 通知权限引导：只在用户还没做过选择时弹一次
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // 不管给没给，都不再重复问
        viewModel.onNotificationPermissionResult()
    }

    if (state.showNotificationPermissionPrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissNotificationPermissionPrompt() },
            title = { Text("开启通知，才能收到周报提醒") },
            text = {
                Column {
                    Text(
                        "这个 App 会在你选定的星期几提醒你「该写周报了」。\n" +
                            "需要系统通知权限才能收到提醒。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "所有内容只存在你自己的手机里，不发送到任何服务器。",
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissNotificationPermissionPrompt()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) {
                    Text("去开启")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissNotificationPermissionPrompt() }) {
                    Text("以后再说")
                }
            },
        )
    }

    // v2.2.0：周次选择弹层
    if (showWeekSheet) {
        WeekPickerSheet(
            current = state.weekRef,
            manual = state.weekManual,
            onPick = { ref ->
                viewModel.onWeekPick(ref)
                showWeekSheet = false
            },
            onReset = {
                viewModel.onWeekManualReset()
                showWeekSheet = false
            },
            onDismiss = { showWeekSheet = false },
        )
    }

    // v2.2.0：解压密码弹层（日期模式用滚轮选）
    if (showPasswordSheet) {
        PasswordSheet(
            defaultPassword = defaultPasswordOf(state.timeRange),
            currentPassword = state.password,
            currentOverride = state.passwordOverride,
            // ⚠️ 开发者开关：强制用「日期密码」（滚轮）模式，用来反复验证滚轮。
            mode = if (DevFlags.passwordDateMode) PasswordMode.DATE else state.passwordMode,
            onDatePick = { viewModel.onPasswordDatePick(it) },
            onCustomPick = { viewModel.onPasswordCustomPick(it) },
            onReset = { viewModel.onPasswordReset() },
            onDismiss = { showPasswordSheet = false },
        )
    }

    // v2.2.0 beta3：本周工作时间的日历（点一天 = 选中那一整周）
    if (showCalendarSheet) {
        WeekCalendarSheet(
            selectedSunday = state.timeRange.toRangeSunday(),
            onPick = { sunday -> viewModel.onWeekRangePick(WeekRange.toDate(sunday)) },
            onDismiss = { showCalendarSheet = false },
        )
    }

    // 第一步：确认是否生成
    if (showFullscreenPreview) {
        FullscreenPreview(
            title = state.previewTitle,
            timeRange = state.previewTimeRange,
            doneWorks = state.previewDone,
            planWorks = state.previewPlan,
            onClose = { showFullscreenPreview = false },
        )
    }

    if (confirmGenerate) {
        AlertDialog(
            onDismissRequest = { confirmGenerate = false },
            title = { Text("确认生成加密 ZIP？") },
            text = {
                Column {
                    Text("将生成 Excel 并打包为 AES-256 加密的 ZIP，保存到「$storageName」。")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "文件名：${state.fileName.ifEmpty { "-" }}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "解压密码：${state.password.ifEmpty { "-" }}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmGenerate = false
                    viewModel.generate { outcome ->
                        when (outcome) {
                            is GenerateOutcome.Success -> {
                                // 旧版行为：生成成功时文件名自动进剪贴板
                                MailHelper.copyToClipboard(context, outcome.fileName)
                                // v2.2.0 beta12：弹成功面板（取代原来的 Toast + 提问两步）
                                successResult = outcome
                                if (autoSendMail) {
                                    // 记住了「每次都直接发」→ 直接发，不再多问一句
                                    if (preferredMailPackage.isNotEmpty()) {
                                        sendGeneratedMail(
                                            context, outcome, preferredMailPackage,
                                        )
                                    } else {
                                        pendingMail = outcome
                                        showMailPicker = true
                                    }
                                }
                            }
                            is GenerateOutcome.Failure -> errorDialog = outcome.message
                        }
                    }
                }) { Text("确认生成") }
            },
            dismissButton = {
                TextButton(onClick = { confirmGenerate = false }) { Text("取消") }
            },
        )
    }

    // 生成成功面板（v2.2.0 beta12）
    successResult?.let { result ->
        GenerateSuccessDialog(
            result = result,
            autoSendMail = autoSendMail,
            firstMailUse = preferredMailPackage.isEmpty(),
            rememberChoice = rememberChoice,
            onRememberChoiceChange = { rememberChoice = it },
            onRegenerate = {
                successResult = null
                // 内容没变，重新走一遍「确认生成」
                confirmGenerate = true
            },
            onOpenDownloads = {
                val ok = openDownloadsFolder(context)
                if (!ok) {
                    Toast.makeText(
                        context,
                        "这个手机没有响应「打开下载目录」，文件已经在「下载」目录里了",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onSendMail = {
                successResult = null
                if (rememberChoice) settings.setAutoSendMail(true)
                if (preferredMailPackage.isNotEmpty()) {
                    sendGeneratedMail(context, result, preferredMailPackage)
                } else {
                    // 还没选过邮箱 App → 先选 App，选完立刻发送
                    pendingMail = result
                    showMailPicker = true
                }
            },
            onShare = {
                successResult = null
                // 系统分享面板：手机自带，能选微信 / 企业微信 / 邮件 / 文件管理器等
                val ok = ShareHelper.shareFile(context, result.file)
                if (!ok) {
                    Toast.makeText(context, "未能拉起系统分享", Toast.LENGTH_SHORT).show()
                }
            },
            onDone = {
                successResult = null
                if (rememberChoice) settings.setAutoSendMail(false)
            },
        )
    }

    // 首次生成：选择要使用的邮箱 App，选完立即发送
    if (showMailPicker) {
        MailPickerDialog(
            apps = mailApps,
            onDismiss = { showMailPicker = false; pendingMail = null },
            onSelect = { pkg ->
                settings.setPreferredMailPackage(pkg)
                showMailPicker = false
                val pending = pendingMail
                pendingMail = null
                if (pending != null) {
                    // ⚠️ 这里要读 StateFlow 的当前值，不能读 Compose state ——
                    //    刚刚 setMailRecipient() 写入的值还没触发重组，state 里还是旧的
                    sendGeneratedMail(context, pending, pkg)
                }
            },
        )
    }

    // 清空两个文本框的二次确认
    if (confirmClearDone) {
        AlertDialog(
            onDismissRequest = { confirmClearDone = false },
            title = { Text("清空「本周已完成工作梳理」？") },
            text = { Text("这个文本框里已输入的内容会被全部清空，且无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearDone = false
                    viewModel.clearDoneWorks()
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDone = false }) { Text("取消") }
            },
        )
    }

    if (confirmClearPlan) {
        AlertDialog(
            onDismissRequest = { confirmClearPlan = false },
            title = { Text("清空「下周工作计划」？") },
            text = { Text("这个文本框里已输入的内容会被全部清空，且无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearPlan = false
                    viewModel.clearPlanWorks()
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearPlan = false }) { Text("取消") }
            },
        )
    }

    errorDialog?.let { message ->
        AlertDialog(
            onDismissRequest = { errorDialog = null },
            title = { Text("提示") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorDialog = null }) { Text("知道了") } },
        )
    }
}

/** 工作记录行 */
@Composable
private fun RecordRow(
    index: Int,
    text: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text("$index", fontSize = 10.sp, color = Color.White)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        // 排序：汇总之前可以手动调顺序
        IconButton(
            onClick = onMoveUp,
            enabled = canMoveUp,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(painterResource(R.drawable.ic_arrow_up),
                contentDescription = "上移",
                tint = if (canMoveUp) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = canMoveDown,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(painterResource(R.drawable.ic_arrow_down),
                contentDescription = "下移",
                tint = if (canMoveDown) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(painterResource(R.drawable.ic_delete),
                contentDescription = "删除",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * 拉起邮箱 App 发送刚生成的周报。
 *
 * 附件是加密 ZIP，主题用报告标题，正文带上解压密码，
 * 收件人取「我的」页配置好的邮箱（没配就不填）。
 */
private fun sendGeneratedMail(
    context: android.content.Context,
    result: GenerateOutcome.Success,
    packageName: String,
) {
    // 邮件只填主题、收件人、附件，正文留空
    // 主题与压缩包名保持一致（旧版也是用 attach.getName() 当主题）
    // 双保险：MailHelper 内部已经兜过异常，这里再兜一层，绝不让 App 因为发邮件崩掉
    val ok = runCatching {
        MailHelper.launchWithAttachment(
            context = context,
            packageName = packageName.ifEmpty { null },
            file = result.file,
            subject = result.fileName,
            body = "",
        )
    }.getOrElse { e ->
        android.util.Log.e("MailHelper", "发送邮件失败", e)
        com.workreport.app.util.AppLog.error("Home", "发送邮件失败", e)
        false
    }
    android.widget.Toast.makeText(
        context,
        if (ok) {
            "压缩包已作为附件带入，主题也带上了，收件人在邮箱里填一下就行"
        } else {
            "未能拉起邮件应用，可在「我的」页重新选择邮箱 App"
        },
        android.widget.Toast.LENGTH_LONG,
    ).show()
}

/** 选择要使用的邮箱 App（首次生成时弹出） */
@Composable
private fun MailPickerDialog(
    apps: List<MailApp>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("用哪个邮箱 App 发送？") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "选好后会带着压缩包打开这个 App，主题和文件名都带好了，" +
                        "收件人在邮箱里填一下就行。这个选择会记住，以后不用再选。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (apps.isEmpty()) {
                    Text(
                        "没有检测到邮箱类应用。请先安装 QQ邮箱 / Gmail / 网易邮箱 / Outlook 等，再回来生成。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    apps.forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelect(app.packageName) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                app.label,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

// ---------------- v2.2.0：周次与密码的辅助计算 ----------------

/**
 * 生效的默认密码 —— **本周工作时间的周四**。
 *
 * ⚠️ 与已发布的 v2.1.2 规则逐字一致（起始日 + 4 天）。
 *    跟周次无关 —— 改周次不会改密码。
 */
private fun defaultPasswordOf(timeRange: String): String {
    val parsed = DateUtils.parseDateRange(timeRange) ?: return ""
    return DateUtils.fmtDate8(DateUtils.getThursday(parsed.first))
}

/** 时间范围文本 → 那一周的周日（给日历用） */
private fun String.toRangeSunday(): LocalDate? {
    val parsed = DateUtils.parseDateRange(this) ?: return null
    return WeekRange.toLocalDate(parsed.first)
}

/**
 * 「本周工作时间」那一行（v2.2.0 beta3）。
 *
 * 现在是**只读**的：范围永远是一整周（周日 ~ 周六），用日历点出来，
 * 不再手打日期 —— 手打很容易打成「起始日不是周日」的半截周。
 *
 * 显示的就是写进 Excel A3 的那一串，格式一个字都不差。
 */
@Composable
private fun RangeField(
    label: String,
    labelIcon: Int,
    value: String,
    onClick: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(labelIcon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value.ifEmpty { "—" },
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
/**
 * 生成成功面板（v2.2.0 beta12）。
 *
 * 一次把三件事说清楚：**文件去哪了 / 解压密码是多少 / 接下来还能干什么**。
 * 以前这三件事分散在 Toast、剪贴板和另一个提问弹窗里，用户得自己拼起来看。
 */
@Composable
private fun GenerateSuccessDialog(
    result: GenerateOutcome.Success,
    autoSendMail: Boolean,
    /** 还没选过邮箱 App（第一次发送） */
    firstMailUse: Boolean,
    rememberChoice: Boolean,
    onRememberChoiceChange: (Boolean) -> Unit,
    onRegenerate: () -> Unit,
    onOpenDownloads: () -> Unit,
    onSendMail: () -> Unit,
    onShare: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDone,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = Color(0xFF00B42A),
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "已生成加密周报",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        text = {
            Column {
                Text(
                    result.fileName,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    // ⚠ 提示必须与事实一致：
                    //    写不进「下载」目录时不能还说「已保存」，
                    //    否则用户会以为文件丢了。
                    if (result.savedToDownloads) {
                        "已保存到系统「下载」目录，并存入「历史报告」。"
                    } else {
                        "已存入「历史报告」；未能写入系统「下载」目录，" +
                            "可在「历史报告」中重新导出。"
                    },
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                // 密码：加大、居中、高亮，且能一键复制
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "解压密码",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                result.password,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 2.sp,
                            )
                        }
                        TextButton(onClick = {
                            MailHelper.copyToClipboard(context, result.password)
                            Toast.makeText(context, "密码已复制", Toast.LENGTH_SHORT).show()
                        }) { Text("复制") }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // ── 主操作：发送邮件 ──
                //
                // ⚠️ v2.2.0 beta12：第一次用的人看到「再发一次邮件」会懵
                //    （明明一次都没发过），而且四个动作平铺在一起、
                //    哪个是「正事」看不出来。
                //    现在把发送提到**主按钮**，其余三个退成小格子。
                Button(
                    onClick = onSendMail,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_send),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (autoSendMail) "再发一次邮件" else "发送到邮箱",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (firstMailUse) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "第一次发送要先选一下邮箱 App（只选一次，之后会记住）",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(12.dp))

                // 其余三个操作
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction(
                        icon = R.drawable.ic_refresh,
                        text = "再生成一份",
                        onClick = onRegenerate,
                        modifier = Modifier.weight(1f),
                    )
                    QuickAction(
                        icon = R.drawable.ic_folder_open,
                        text = "打开下载目录",
                        onClick = onOpenDownloads,
                        modifier = Modifier.weight(1f),
                    )
                    QuickAction(
                        icon = R.drawable.ic_share,
                        text = "系统分享",
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (!autoSendMail) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = rememberChoice,
                            onCheckedChange = onRememberChoiceChange,
                        )
                        Text(
                            "记住我的选择，以后每次生成后都直接拉起邮箱 App 发送",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDone) { Text("完成") }
        },
    )
}

/** 成功面板里的一个快捷操作 */
@Composable
private fun QuickAction(
    icon: Int,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 打开系统「下载」目录。
 *
 * 用 DocumentsUI 的标准入口。部分 ROM 不认这个 URI 会抛异常 ——
 * 这时返回 false，由调用方给个提示（文件其实已经存进去了）。
 */
private fun openDownloadsFolder(context: android.content.Context): Boolean = runCatching {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
        setDataAndType(
            android.net.Uri.parse(
                "content://com.android.externalstorage.documents/document/primary%3ADownload",
            ),
            "resource/folder",
        )
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
    true
}.getOrElse { false }
