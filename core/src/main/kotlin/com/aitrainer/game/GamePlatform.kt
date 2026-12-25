package com.aitrainer.game

import com.aitrainer.game.director.DirectorHost

/**
 * 游戏要用到、但只有手机系统才能做的事（报错日志、存档文件等）。
 * 安卓版在 android/ 里的 AndroidPlatform 实现；没有实现时传 null，游戏照常跑（没有日志和存档按钮）。
 */
interface GamePlatform {
    /** 游戏版本号（安卓的 versionName），写进存档 */
    val appVersion: String

    /** 记一条报错到手机上的报错日志（不会闪退的那种错，比如音乐读不出来） */
    fun logError(where: String, error: Throwable? = null, detail: String = "")

    /** 把报错日志导出：存到手机「下载/AI训练师」并打开分享，结果用系统提示告诉玩家 */
    fun exportLog()

    /**
     * 把存档写成文件（安卓 10+：「下载/AI训练师/fileName」）。在游戏线程调用，写完马上回调：
     * onDone(成功了吗, 成功时是给玩家看的保存位置，失败时是原因)
     */
    fun writeSave(fileName: String, text: String, onDone: (Boolean, String) -> Unit)

    /** 记录启动阶段（用于定位原生闪退或卡死位置），默认空实现 */
    fun markBoot(step: String) {}

    /**
     * 弹出手机自带的选文件窗口，让玩家选存档文件。之后在游戏线程回调：
     * 选中并读出来 → onPicked(文件内容, null)；玩家取消 → onPicked(null, null)；读失败 → onPicked(null, 原因)
     */
    fun pickSave(onPicked: (String?, String?) -> Unit)

    /**
     * AI 导演的平台能力（Keystore 凭据、本机存储目录、系统输入框）。
     * 没有实现时返回 null：导演设置不可用，游戏行为零变化。
     */
    fun directorHost(): DirectorHost? = null
}
