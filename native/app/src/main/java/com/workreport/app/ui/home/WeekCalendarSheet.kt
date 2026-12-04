package com.workreport.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.annotation.DrawableRes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workreport.app.R
import com.workreport.app.ui.common.Motion
import com.workreport.app.util.CalendarCell
import com.workreport.app.util.CalendarMonth
import com.workreport.app.util.WeekRange
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * 「本周工作时间」的日历弹层（v2.2.0 beta3 起）。
 *
 * 规则（用户定的）：
 *  - **点任意一天** → 选中它所在的**那一整周**（周日 ~ 周六）；
 *  - 整周用一条**连续的胶囊色带**标出来；
 *  - 跨月的那一周，在**两个月视图里都高亮**；
 *  - 邻月日期灰着显示，但**照样能点**；
 *  - 左右**跟手滑动**切月，松手才吸附。
 *
 * ── v2.2.0 beta6：样式重做 ──
 *
 * beta4 真机反馈「样式不好看，而且样式重叠了」。两个原因：
 *
 *  1) **色带是分段拼出来的**（首尾两个半圆 + 中间几个矩形），
 *     深浅不一的色块互相压在一起，看着像两层东西叠着。
 *     现在改成：**整周画成一条连续的圆角胶囊**
 *     —— 网格的一行 = 一个完整的周（日~六），所以整行高亮即可，
 *     不存在分段，也就不存在接缝。
 *  2) **点击反馈是矩形涟漪**，压在色带上就是一块突兀的灰方块。
 *     现在把点击区域收进**圆形数字**里，涟漪自然是圆的。
 *
 * 这个组件是自己写的（没用 Material3 的 DateRangePicker）——
 * 官方那个做不到「点一天选整周」「整周连条高亮」「跟手滑动切月」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekCalendarSheet(
    /** 当前选中的那一周的周日 */
    selectedSunday: LocalDate?,
    /** 用户点了某一天 → 回调那一周的周日 */
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }

    // 弹层里先自己选，点「确定」才生效
    var pending by remember { mutableStateOf(selectedSunday) }
    var month by remember { mutableStateOf(YearMonth.from(selectedSunday ?: today)) }

    val fmt = remember { DateTimeFormatter.ofPattern("yyyy.MM.dd") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            // ── 标题（图标 + 文字，跟页面上的卡片标题同一套样式）──
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "选择本周工作时间",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "点击任意日期即可选中该日期所在的完整一周；左右滑动可切换月份。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            // ── 当前选中的范围（淡色胶囊，和 App 里其它强调块同一套写法）──
            val shown = pending
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (shown == null) {
                        "尚未选择"
                    } else {
                        fmt.format(shown) + " → " + fmt.format(shown.plusDays(6))
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(14.dp))

            // 月视图（可跟手滑动）
            // 星期头在 MonthPager 内部，跟着标题与网格排在一起
            MonthPager(
                month = month,
                onMonthChange = { month = it },
                selectedSunday = pending,
                today = today,
                onDayClick = { pending = WeekRange.sundayOf(it) },
            )

            Spacer(Modifier.height(16.dp))

            // 底部按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SheetButton(
                    text = "取消",
                    primary = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                SheetButton(
                    text = "确定",
                    primary = true,
                    onClick = {
                        pending?.let { onPick(it) }
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 月视图 + 跟手滑动切月。
 *
 * 三个月份并排放在一行里（上一月 / 本月 / 下一月），
 * 中间那个对齐屏幕；手指往左拖，整行跟着走，
 * 松手时看拖过没过一半：过了就切月并把行重新对齐，没过就弹回来。
 */
@Composable
private fun MonthPager(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    selectedSunday: LocalDate?,
    today: LocalDate,
    onDayClick: (LocalDate) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    /** 拖动位移（0 = 对齐本月） */
    var offset by remember { mutableFloatStateOf(0f) }
    /** 动画任务：用户再次按下时要把它掐掉，不然会和手指打架 */
    var animJob by remember { mutableStateOf<Job?>(null) }
    /** 标题滑动的方向 */
    var forward by remember { mutableStateOf(true) }
    // ⚠️ pointerInput(Unit) 不会因为参数变化而重建，
    //    所以这里要用 rememberUpdatedState 拿「当下的那个月」，
    //    否则翻过一次月之后再滑动，会拿旧月份去算下一月。
    val currentMonth by rememberUpdatedState(month)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            // ⚠️ 拖动检测挂在**外层容器**上，不是那行三页上 ——
            //    挂错地方的话 size 会变成三页的宽度，阈值就大了一倍。
            .pointerInput(Unit) {
                val w = size.width.toFloat()
                detectHorizontalDragGestures(
                    onDragStart = { animJob?.cancel() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offset = (offset + dragAmount).coerceIn(-w * 1.25f, w * 1.25f)
                    },
                    onDragEnd = {
                        val target = when {
                            offset < -w * 0.28f -> -w
                            offset > w * 0.28f -> w
                            else -> 0f
                        }
                        animJob = scope.launch {
                            animate(
                                initialValue = offset,
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = Motion.duration(Motion.MEDIUM),
                                    easing = FastOutSlowInEasing,
                                ),
                            ) { v, _ -> offset = v }
                            when {
                                target == -w -> {
                                    forward = true
                                    onMonthChange(currentMonth.plusMonths(1))
                                }
                                target == w -> {
                                    forward = false
                                    onMonthChange(currentMonth.minusMonths(1))
                                }
                            }
                            offset = 0f
                        }
                    },
                    onDragCancel = { animJob?.cancel() },
                )
            },
    ) {
        // 一页的宽度（像素）—— 用于跟手滑动时的位移与吸附目标
        val pageWidth = with(density) { maxWidth.toPx() }

        // ⚠️ Box 里的子控件默认是**叠**在一起的 ——
        //    标题和月视图必须放进同一个 Column，否则会重叠。
        Column(modifier = Modifier.fillMaxWidth()) {

            // ── 月份标题 + 左右箭头 ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = month,
                    transitionSpec = {
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(
                            animationSpec = tween(durationMillis = Motion.duration(Motion.NORMAL)),
                        ) { dir * it / 3 } + fadeIn(tween(durationMillis = Motion.duration(Motion.NORMAL)))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(durationMillis = Motion.duration(Motion.NORMAL)),
                            ) { -dir * it / 3 } + fadeOut(tween(durationMillis = Motion.duration(Motion.NORMAL))))
                    },
                    label = "monthTitle",
                    modifier = Modifier.weight(1f),
                ) { m ->
                    Text(
                        // ⚠️ 必须用 monthValue —— m.month 是 Month 枚举，
                        //    直接拼会变成「2026年SEPTEMBER月」
                        "${m.year}年${m.monthValue}月",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                ArrowButton(R.drawable.ic_chevron_left, "上一月") {
                    forward = false
                    animJob = scope.launch {
                        animate(
                            initialValue = 0f,
                            targetValue = pageWidth,
                            animationSpec = tween(
                                durationMillis = Motion.duration(Motion.MEDIUM),
                                easing = FastOutSlowInEasing,
                            ),
                        ) { v, _ -> offset = v }
                        onMonthChange(month.minusMonths(1))
                        offset = 0f
                    }
                }
                Spacer(Modifier.width(6.dp))
                ArrowButton(R.drawable.ic_chevron_right, "下一月") {
                    forward = true
                    animJob = scope.launch {
                        animate(
                            initialValue = 0f,
                            targetValue = -pageWidth,
                            animationSpec = tween(
                                durationMillis = Motion.duration(Motion.MEDIUM),
                                easing = FastOutSlowInEasing,
                            ),
                        ) { v, _ -> offset = v }
                        onMonthChange(month.plusMonths(1))
                        offset = 0f
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            // ── 星期头 ──
            Row(Modifier.fillMaxWidth()) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { d ->
                    Text(
                        d,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))

            // ── 三个月份叠在一起 ──
            //
            // ⚠️ 踩过的坑（beta3 真机空白）：三个「固定宽度」的月份排进 Row 里，
            //    第一个会把整行宽度吃光，后面两个被挤成 0 宽 ——
            //    再加上整行要平移一页，第一个正好被推出屏幕，
            //    结果整页日历全白，一个格子都看不见。
            //
            //    现在用 Box 叠放：三个都填满容器宽（宽度有界，不会被挤扁），
            //    再各自用 graphicsLayer 平移到自己的位置。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GRID_HEIGHT)
                    .clipToBounds(),
            ) {
                MonthGrid(
                    month = month.minusMonths(1),
                    selectedSunday = selectedSunday,
                    today = today,
                    onDayClick = onDayClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = -pageWidth + offset },
                )
                MonthGrid(
                    month = month,
                    selectedSunday = selectedSunday,
                    today = today,
                    onDayClick = onDayClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = offset },
                )
                MonthGrid(
                    month = month.plusMonths(1),
                    selectedSunday = selectedSunday,
                    today = today,
                    onDayClick = onDayClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = pageWidth + offset },
                )
            }
        }
    }
}

/** 一个月的 6 行 × 7 列 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedSunday: LocalDate?,
    today: LocalDate,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cells = remember(month, today) { CalendarMonth.cells(month, today) }
    val bandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

    Column(modifier = modifier) {
        for (row in 0 until CalendarMonth.ROWS) {
            // ⚠️ 网格的**每一行就是一个完整的周**（第 0 列是周日，第 6 列是周六），
            //    所以「这一行是不是选中周」只要比第一格的日期就行 ——
            //    整行高亮就是一条连续的胶囊，不存在分段拼接，也就没有接缝。
            val rowSelected = selectedSunday != null &&
                cells[row * CalendarMonth.COLS].date == selectedSunday
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CELL_HEIGHT)
                    .drawBehind {
                        if (rowSelected) {
                            val radius = BAND_HEIGHT.toPx() / 2f
                            val inset = 3.dp.toPx()
                            drawRoundRect(
                                color = bandColor,
                                topLeft = Offset(inset, (size.height - BAND_HEIGHT.toPx()) / 2f),
                                size = Size(size.width - inset * 2f, BAND_HEIGHT.toPx()),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        }
                    },
            ) {
                for (col in 0 until CalendarMonth.COLS) {
                    val cell = cells[row * CalendarMonth.COLS + col]
                    DayCell(
                        cell = cell,
                        inSelectedWeek = rowSelected,
                        onDayClick = onDayClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * 日历里的一格。
 *
 * 整周高亮画在**行**上（一条连续胶囊）；
 * 这一格只负责数字本身，以及点它。
 *
 * ⚠️ 点击区域是**圆形数字**，不是整格 ——
 *    整格点击的涟漪是矩形，压在色带上就是一块突兀的灰方块（beta4 真机看到的效果）。
 */
@Composable
private fun DayCell(
    cell: CalendarCell,
    /** 是否属于选中的一整周 */
    inSelectedWeek: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.height(CELL_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(NUMBER_SIZE)
                .clip(CircleShape)
                .clickable { onDayClick(cell.date) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                fontSize = 15.sp,
                fontWeight = if (inSelectedWeek || cell.isToday) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Normal
                },
                color = when {
                    // 选中周：整周用主色文字，一眼能看出是连成一片的一周
                    inSelectedWeek -> primary
                    // 今天：也用主色，但不加底色（避免又叠出一块色块）
                    cell.isToday -> primary
                    // 邻月日期：淡到几乎看不见，只留个位置感
                    !cell.inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

/** 每一格的高度 */
private val CELL_HEIGHT = 46.dp

/** 数字圆形（也就是点击热区）的大小 */
private val NUMBER_SIZE = 36.dp

/** 整周色带的高度 */
private val BAND_HEIGHT = 40.dp

/** 整个月视图的高度（6 行） */
private val GRID_HEIGHT = CELL_HEIGHT * CalendarMonth.ROWS

@Composable
private fun ArrowButton(
    /** 自绘矢量图标（App 内不使用 Material Icons） */
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun SheetButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (primary) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
