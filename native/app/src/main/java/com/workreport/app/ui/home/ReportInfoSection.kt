package com.workreport.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workreport.app.R
import com.workreport.app.domain.model.PasswordMode
import com.workreport.app.ui.common.Motion
import com.workreport.app.domain.model.WeekRef
import com.workreport.app.util.DateUtils
import com.workreport.app.util.WeekOptions
import com.workreport.app.util.WeekRange
import androidx.compose.foundation.text.KeyboardOptions
import java.time.LocalDate
import java.util.Date

/**
 * 首页顶部的「报告信息」卡（v2.2.0 起）。
 *
 * 三行：
 *  - 周次：点开底部弹层选（月份 + 第几周），可手动指定；
 *  - 解压密码：点开可改（默认是本周工作时间的周四）；
 *  - 文件名：只读，给用户看最终产物长什么样。
 *
 * ⚠️ v2.2.0 beta3：**周次与解压密码彻底解耦**。
 *    改周次只动「文件名年月周」和「Excel 标题月份」，
 *    解压密码一个字符都不动；密码只跟着「本周工作时间」走。
 */
@Composable
fun ReportInfoCard(
    weekLabel: String,
    /**
     * 周次与时间范围不一致时的那行小字（跨月时说明白）。
     * null = 不需要说明。
     */
    weekNote: String? = null,
    password: String,
    passwordEdited: Boolean,
    fileName: String,
    partialWeek: Boolean,
    onWeekClick: () -> Unit,
    onPasswordClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            "报告信息",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(Modifier.height(6.dp))

        // 说明文字一律放在点击后弹出的面板里，
        // 卡片上只留「名称 + 当前值」，保持干净。
        InfoRow(
            icon = R.drawable.ic_calendar,
            label = "周次",
            value = weekLabel,
            note = weekNote,
            onClick = onWeekClick,
        )
        InfoRow(
            icon = R.drawable.ic_lock,
            label = "解压密码",
            value = password,
            note = null,
            badge = if (passwordEdited) "已改" else null,
            onClick = onPasswordClick,
        )
        InfoRow(
            icon = R.drawable.ic_document,
            label = "文件名",
            value = fileName,
            note = null,
            onClick = null,
            valueSize = 12.5.sp,
        )

        // 只有「工作时间不完整」这种必须提醒的情况才在这里说话，
        // 其它说明一律放到对应的弹层里。
        if (partialWeek) {
            Spacer(Modifier.height(4.dp))
            Text(
                "⚠ 当前工作时间不是完整的一周（应为周日至周六），请通过日历重新选择。",
                fontSize = 10.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: Int,
    label: String,
    value: String,
    note: String?,
    badge: String? = null,
    valueSize: androidx.compose.ui.unit.TextUnit = 15.sp,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value,
                    fontSize = valueSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(7.dp))
                    Text(
                        badge,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            if (!note.isNullOrBlank()) {
                Text(
                    note,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    // ⚠️ v2.2.0 beta12：说明文字改成**两行** ——
                    //    跨月说明比较长，系统字体放大到 1.3x 时一行放不下，
                    //    单行会被截成「…」，反而看不懂在说什么。
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            Image(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier
                    .size(16.dp)
                    .align(Alignment.CenterVertically),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
            )
        }
    }
}

/**
 * 「上一周 / 本周 / 下一周」一体式分段控件（v2.2.0 起）。
 *
 * ⚠️ v2.2.0 beta3：只挪**本周工作时间**（±7 天），
 *    周次标签不动 —— 周次是用户给这周起的名字，不该被快捷键偷偷改掉。
 */
@Composable
fun WeekNavRow(
    onShift: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f), RoundedCornerShape(11.dp))
            .background(MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        listOf("‹ 上一周" to -1, "本周" to 0, "下一周 ›" to 1).forEach { (label, delta) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onShift(delta) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 周次选择弹层（v2.2.0）。
 *
 * 两层：先横向滑动的**归属月份**，再该月的**第几周**。
 *
 * ⚠️ 列表里只出现**完整七天**的周 —— 一周七天是红线，
 *    「当月 1 号到首个周日之前」那种只有几天的段落不会出现。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekPickerSheet(
    current: WeekRef?,
    manual: Boolean,
    onPick: (WeekRef) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var monthKey by remember {
        val c = java.util.Calendar.getInstance()
        val init = current ?: WeekRef(
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH) + 1,
            1,
        )
        mutableStateOf("%04d-%02d".format(init.year, init.month))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                "选择周次",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "周次用于生成文件名与报告标题中的年月周信息。手动指定周次不会影响解压密码。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            // 月份：横向滑动
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val base = monthKey
                val (by, bm) = base.split("-").let { it[0].toInt() to it[1].toInt() }
                items((-2..3).map { offset ->
                    var y = by
                    var m = bm + offset
                    while (m > 12) { m -= 12; y += 1 }
                    while (m < 1) { m += 12; y -= 1 }
                    "%04d-%02d".format(y, m)
                }) { key ->
                    val parts = key.split("-")
                    MonthChip(
                        text = "${parts[0]}年${parts[1].toInt()}月",
                        selected = key == monthKey,
                        onClick = { monthKey = key },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 该月的各周
            //
            // ⚠️ v2.2.0 beta6：换月份时要有动画 ——
            //    以前是「啪」地一下整块换掉，跟 App 里其它地方不一致。
            //    现在用与日历弹层月份标题**同一套规格**：横向滑动 + 淡入淡出，
            //    方向跟着月份走的（往后翻就往左滑，往前翻就往右滑）。
            AnimatedContent(
                targetState = monthKey,
                transitionSpec = {
                    val dir = if (monthOrdinal(targetState) >= monthOrdinal(initialState)) 1 else -1
                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = Motion.duration(Motion.NORMAL)),
                    ) { dir * it / 3 } + fadeIn(tween(durationMillis = Motion.duration(Motion.NORMAL)))) togetherWith
                        (slideOutHorizontally(
                            animationSpec = tween(durationMillis = Motion.duration(Motion.NORMAL)),
                        ) { -dir * it / 3 } + fadeOut(tween(durationMillis = Motion.duration(Motion.NORMAL))))
                },
                label = "weekList",
            ) { key ->
                val parts = key.split("-")
                val weeks = WeekOptions.ofMonth(parts[0].toInt(), parts[1].toInt())
                Column {
                    weeks.forEach { option ->
                        val selected = current?.let {
                            it.year == option.year &&
                                it.month == option.month &&
                                it.weekNum == option.weekNum
                        } ?: false
                        WeekRow(
                            label = option.label,
                            selected = selected,
                            onClick = { onPick(option.ref) },
                        )
                    }
                }
            }

            if (manual) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onReset() }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "↺ 恢复自动（按工作日期自动计算）",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "修改周次仅影响文件名与报告标题；工作日期与解压密码保持不变。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

/**
 * 周次与时间范围**对不上**时的那行小字（v2.2.0 beta12）。
 *
 * 跨月的那一周（比如 2026.11.29 - 12.05）在文件名里只写**一个月**，
 * 用户很容易以为日期写错了 —— 这里把话说清楚。
 *
 * @param timeRange 工作时间（yyyy.MM.dd-yyyy.MM.dd）
 * @param weekLabel 卡片上显示的周次文字
 * @param weekRef 当前生效的周次（null = 还没算出来）
 * @return null = 不需要说明
 */
fun weekRangeNote(
    timeRange: String,
    weekLabel: String,
    weekRef: WeekRef?,
): String? {
    val parsed = DateUtils.parseDateRange(timeRange) ?: return null
    val start = parsed.first
    val end = parsed.second
    val sc = java.util.Calendar.getInstance().apply { time = start }
    val ec = java.util.Calendar.getInstance().apply { time = end }
    val sameMonth = sc.get(java.util.Calendar.YEAR) == ec.get(java.util.Calendar.YEAR) &&
        sc.get(java.util.Calendar.MONTH) == ec.get(java.util.Calendar.MONTH)
    val labelMismatch = weekRef != null && (
        weekRef.year != sc.get(java.util.Calendar.YEAR) ||
            weekRef.month != sc.get(java.util.Calendar.MONTH) + 1
        )
    if (sameMonth && !labelMismatch) return null
    // ⚠️ v2.2.0 beta14：**恢复原来的说明文字**（含时间范围）。
    //    beta13 误以为用户嫌这行太长，其实用户嫌的是**弹层里**每行右边那段日期。
    //    这里就把说明写全：文件名按哪一周 + 真实的工作日期范围 + 为什么会不一致。
    val tail = if (!sameMonth) "（跨月）" else "（与周次月份不一致）"
    return "文件名按 $weekLabel；时间范围 " +
        DateUtils.fmtDate(start) + " - " + DateUtils.fmtDate(end) + tail
}

/**
 * 「2026-11」→ 2026×12+11。
 *
 * 用来比较两个月份谁在前 —— 动画方向要跟着月份走的。
 */
private fun monthOrdinal(key: String): Int {
    val parts = key.split("-")
    return parts[0].toInt() * 12 + parts[1].toInt()
}

@Composable
private fun MonthChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 12.5.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun WeekRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                else Color.Transparent
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
                RoundedCornerShape(13.dp),
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(
                    1.5.dp,
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    RoundedCornerShape(9.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 解压密码弹层（v2.2.0）。
 *
 * 两种模式（用户定的）：
 *  - [PasswordMode.DATE]：**滚轮**选日期（年 / 月 / 日三列竖滑）
 *  - [PasswordMode.CUSTOM]：任意字符的自定义密码
 *
 * ⚠️ v2.2.0 beta3：**弹层里先自己选，点「确定」才写回**。
 *    这样「只是打开看了一眼」绝对不会把默认密码锁死
 *    —— beta2 就是栽在这儿（Compose 的输入框会在获得焦点时回调，
 *    把没改过的默认值写成了"用户手动设的密码"）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordSheet(
    /** 本周工作时间的周四（默认密码） */
    defaultPassword: String,
    /** 当前生效的密码 */
    currentPassword: String,
    /** 用户手动设过的值（没有就是 null） */
    currentOverride: String?,
    mode: PasswordMode,
    /** 确定：日期模式下提交选中的那天 */
    onDatePick: (Date) -> Unit,
    /** 确定：自定义模式下提交这段文字 */
    onCustomPick: (String) -> Unit,
    /** 恢复默认（本周工作时间的周四） */
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var localMode by remember { mutableStateOf(mode) }
    var customText by remember { mutableStateOf(currentOverride ?: "") }
    var wheelDate by remember {
        mutableStateOf(
            parseDate8(currentPassword)
                ?: parseDate8(defaultPassword)
                ?: LocalDate.now()
        )
    }

    val preview = if (localMode == PasswordMode.DATE) {
        DateUtils.fmtDate8(WeekRange.toDate(wheelDate))
    } else {
        customText.trim().ifEmpty { defaultPassword }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                "解压密码",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "默认取所选工作周的周四日期；手动设置后即固定。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            // ── 密码预览：放大、置顶、居中高亮（v2.2.0 beta12）──
            //
            // 以前密码写在滚轮**下面**，用户得盯着中间那一格才知道密码是多少。
            // 现在提到弹层最上面，加大、居中、高亮 —— 滑轮子时这里实时跟着变。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                    .padding(vertical = 12.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = preview,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 3.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (localMode == PasswordMode.DATE) {
                            "将作为解压密码"
                        } else {
                            "自定义解压密码"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            // 模式切换
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(3.dp),
            ) {
                ModeTab("日期密码", localMode == PasswordMode.DATE) {
                    localMode = PasswordMode.DATE
                }
                ModeTab("自定义密码", localMode == PasswordMode.CUSTOM) {
                    localMode = PasswordMode.CUSTOM
                }
            }
            Spacer(Modifier.height(14.dp))

            if (localMode == PasswordMode.DATE) {
                DateWheel(
                    initialDate = wheelDate,
                    onDateChange = { wheelDate = it },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "确认后将以所选日期作为解压密码；如需恢复默认，请使用下方「恢复默认」。",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { raw ->
                        if (raw != customText) customText = raw
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("自定义密码") },
                    placeholder = { Text("自己写一个密码") },
                    shape = RoundedCornerShape(13.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    ),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "可输入任意字符作为解压密码；留空表示使用所选工作周的周四日期。",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "↺ 恢复默认（所选工作周的周四日期）",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onReset()
                        onDismiss()
                    }
                    .padding(vertical = 10.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "手动设置密码后，「识别外部压缩包」无法从文件名反推出密码，此时需手动输入。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(14.dp))
            SheetButton(
                text = "确定",
                primary = true,
                onClick = {
                    if (localMode == PasswordMode.DATE) {
                        onDatePick(WeekRange.toDate(wheelDate))
                    } else {
                        onCustomPick(customText)
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 「yyyyMMdd」→ 日期；不是日期就返回 null */
private fun parseDate8(text: String): LocalDate? {
    if (text.length != 8 || !text.all { it.isDigit() }) return null
    return try {
        LocalDate.of(text.substring(0, 4).toInt(), text.substring(4, 6).toInt(), text.substring(6, 8).toInt())
    } catch (e: Exception) {
        null
    }
}

@Composable
private fun RowScope.ModeTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 9.dp),
    )
}
