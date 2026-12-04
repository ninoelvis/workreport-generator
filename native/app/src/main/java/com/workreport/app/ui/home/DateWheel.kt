package com.workreport.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 日期滚轮（v2.2.0 beta3）：年 / 月 / 日 三列，竖着滑。
 *
 * 为什么不手打 8 位数字：
 *  - 手打要按 8 次，还容易打错；
 *  - 滑轮选出来的日期一眼就能看出是哪天。
 *
 * 手感：
 *  - 手指跟着走，中间那一行实时高亮（粗体 + 深色 + 选中框）；
 *  - 松手自动吸附到最近的一格，并把它当成选中的值。
 *
 * 自己写的（没引第三方控件）：
 *  - [androidx.compose.foundation.lazy.LazyColumn] 的默认吸附是「贴边」，
 *    不是「居中」，做不出滚轮那种中间对齐的手感；
 *  - 这里用普通 Column + 滚动，自己算居中的那一格，松手再吸附。
 */
@Composable
fun DateWheel(
    /** 初始日期 */
    initialDate: LocalDate,
    /** 选中的日期变了就回调（滑动过程中也会实时回调） */
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    var year by remember { mutableStateOf(initialDate.year) }
    var month by remember { mutableStateOf(initialDate.monthValue) }
    var day by remember { mutableStateOf(initialDate.dayOfMonth) }

    val years = remember(today.year, initialDate.year) {
        val lo = minOf(today.year, initialDate.year) - 8
        val hi = maxOf(today.year, initialDate.year) + 8
        (lo..hi).toList()
    }
    val maxDay = remember(year, month) { YearMonth.of(year, month).lengthOfMonth() }
    val safeDay = day.coerceIn(1, maxDay)
    val days = remember(maxDay) { (1..maxDay).toList() }

    LaunchedEffect(year, month, safeDay) {
        onDateChange(LocalDate.of(year, month, safeDay))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 列标题
        Row(Modifier.fillMaxWidth()) {
            listOf("年", "月", "日").forEach { label ->
                Text(
                    label,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_VIEWPORT),
        ) {
            // 选中框（画在滚轮下面）
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(WHEEL_ITEM)
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)),
            )
            Row(Modifier.fillMaxWidth()) {
                WheelColumn(
                    items = years,
                    selectedIndex = years.indexOf(year).coerceAtLeast(0),
                    onValueChange = { year = it },
                    modifier = Modifier.weight(1f),
                )
                WheelColumn(
                    items = (1..12).toList(),
                    selectedIndex = month - 1,
                    // ⚠️ 回调的是**格子里显示的那个数**，不是序号。
                    //    曾经写成 it + 1（把值当序号）→ 月份会跑到 13 →
                    //    YearMonth.of(2026, 13) 直接抛 DateTimeException → App 闪退。
                    onValueChange = { month = it },
                    modifier = Modifier.weight(1f),
                )
                WheelColumn(
                    items = days,
                    selectedIndex = safeDay - 1,
                    // ⚠️ 同上：日期列也曾差一天（选 15 存成 16）。
                    onValueChange = { day = it },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 一列滚轮。
 *
 * ⚠️ [onValueChange] 回调的是**格子里显示的值**，不是序号。
 *    v2.2.0 beta6 真机闪退的根因就是这个：月份列把回调当序号用
 *    （`month = it + 1`），月份一路跑到 13，
 *    `YearMonth.of(year, 13)` 抛 DateTimeException，App 当场闪退。
 */
@Composable
private fun WheelColumn(
    items: List<Int>,
    /** 外面指定的选中项（外部改了要滚过去） */
    selectedIndex: Int,
    /** 用户滚出来的**值**（不是序号） */
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val itemPx = with(density) { WHEEL_ITEM.toPx() }
    val scrollState = rememberScrollState()

    /**
     * 停在中间那一格的序号 —— 跟着手指实时变。
     *
     * ⚠️ 这里**不能**再加半个格子的偏移。
     *
     *    内容结构是「上边距 + 各格 + 下边距」，边距刚好把某一格的中心
     *    对到视口中线 —— 第 i 格的中心正好落在 scroll = i × 格高 上。
     *    多加半格会让高亮整体偏一格：
     *    真机上表现为「选中的那天没高亮，高亮跑到隔壁那天去了」。
     */
    val liveIndex by remember(items) {
        derivedStateOf {
            if (items.isEmpty()) {
                0
            } else {
                (scrollState.value / itemPx)
                    .roundToInt()
                    .coerceIn(0, items.lastIndex)
            }
        }
    }

    // 外面改了选中项 → 滚过去
    LaunchedEffect(selectedIndex) {
        val target = (selectedIndex * itemPx).roundToInt()
        if (abs(scrollState.value - target) > 0.5f) scrollState.scrollTo(target)
    }

    /**
     * 当前这一列的候选项。
     *
     * ⚠️ 下面的吸附协程是**长生命周期**的（key 只有 scrollState），
     *    它读到的必须是「当下的」那一份列表 ——
     *    直接捕获参数会拿到创建协程时的旧列表（每个月的天数是变的），
     *    取值就会错。
     */
    val currentItems by rememberUpdatedState(items)

    /**
     * 松手 → 吸附到中间那一格。
     *
     * ⚠️ 这里用 [snapshotFlow] 监听「滚动结束」，
     *    **不能**把 LaunchedEffect 的 key 设成 isScrollInProgress ——
     *    那样动画一开始，effect 就会因为 key 变化被重启，
     *    正在跑的 animateScrollTo 会被一起取消，吸附直接失效。
     */
    LaunchedEffect(scrollState) {
        var userMoved = false
        snapshotFlow { scrollState.isScrollInProgress }.collect { busy ->
            if (busy) {
                userMoved = true
            } else if (userMoved) {
                userMoved = false
                val list = currentItems
                if (list.isEmpty()) return@collect
                // ⚠️ 序号必须在这里**现算**，不能用外面捕获的 liveIndex ——
                //    那个值是创建协程时的那一份，列表一换就过期了。
                val index = (scrollState.value / itemPx)
                    .roundToInt()
                    .coerceIn(0, list.lastIndex)
                val target = (index * itemPx).roundToInt()
                if (abs(scrollState.value - target) > 0.5f) {
                    scrollState.animateScrollTo(target)
                }
                onValueChange(wheelValue(list, index))
            }
        }
    }

    Column(
        modifier = modifier
            .height(WHEEL_VIEWPORT)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height((WHEEL_VIEWPORT - WHEEL_ITEM) / 2))
        items.forEachIndexed { index, value ->
            val selected = index == liveIndex
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WHEEL_ITEM),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = value.toString(),
                    fontSize = if (selected) 17.sp else 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                )
            }
        }
        Spacer(Modifier.height((WHEEL_VIEWPORT - WHEEL_ITEM) / 2))
    }
}

/**
 * 滚轮一列：把「停下的那一格」换算成它显示的值。
 *
 * ⚠️ 越界的序号必须夹回范围内，不能抛异常 ——
 *    月份一旦跑到 13，`YearMonth.of` 就会抛 DateTimeException，App 当场闪退
 *    （v2.2.0 beta6 真机事故）。
 */
internal fun wheelValue(items: List<Int>, index: Int): Int {
    if (items.isEmpty()) return 0
    return items[index.coerceIn(0, items.lastIndex)]
}

/** 滚轮一格的高度 */
private val WHEEL_ITEM = 40.dp

/** 滚轮可见高度（4 格多一点） */
private val WHEEL_VIEWPORT = 168.dp
