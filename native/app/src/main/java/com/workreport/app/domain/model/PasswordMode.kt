package com.workreport.app.domain.model

/**
 * 解压密码的输入模式（v2.2.0 起）。
 *
 * 默认是 [DATE]：取所选周的**周四日期**，格式 `yyyyMMdd` —— 与旧版完全一致。
 * 切到 [CUSTOM] 后可以自己写任意密码。
 */
enum class PasswordMode {
    /** 日期密码：所选周周四的 8 位日期 */
    DATE,

    /** 自定义密码：用户自己写的任意字符串 */
    CUSTOM,
}
