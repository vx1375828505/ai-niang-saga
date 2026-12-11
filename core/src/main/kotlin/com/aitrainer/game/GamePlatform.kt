package com.aitrainer.game

/**
 * 游戏要用到、但只有手机系统才能做的事（报错日志等）。
 * 安卓版在 android/ 里的 ErrorLog 实现；没有实现时传 null，游戏照常跑。
 */
interface GamePlatform {
    /** 记一条报错到手机上的报错日志（不会闪退的那种错，比如音乐读不出来） */
    fun logError(where: String, error: Throwable? = null, detail: String = "")

    /** 把报错日志导出：存到手机「下载/AI训练师」并打开分享，结果用系统提示告诉玩家 */
    fun exportLog()
}
