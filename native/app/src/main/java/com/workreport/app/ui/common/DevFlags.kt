package com.workreport.app.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 开发者调试开关（v2.2.0 beta11 起）。
 *
 * 只在「我的 → 关于 → 连点版本号 7 次」进去的调试页里能改，
 * 默认全部关闭，**不影响正常用户**。
 *
 * 存在的意义：v2.2.0 新增的「日历选整周 / 周次手动指定 / 密码滚轮」这些交互，
 * 在真机上很难刻意造出「异常情况」来验证 —— 这些开关就是用来造异常的。
 */
object DevFlags {

    /**
     * 强制显示「当前工作时间不是完整的一周」告警。
     *
     * 正常情况下时间范围永远是日历选出来的一整周，这个告警几乎不会出现；
     * 打开它就能检查告警的位置、文案与排版。
     */
    var forcePartialWeekWarning by mutableStateOf(false)

    /**
     * 解压密码弹层默认用「日期密码」（滚轮）模式。
     *
     * 用来反复验证日期滚轮 —— beta7 修过一次「快速滑动月份会闪退」。
     */
    var passwordDateMode by mutableStateOf(false)
}
