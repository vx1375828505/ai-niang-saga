package com.aitrainer.game

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 报错日志：先装上，后面启动时出的错也能记下来
        val errorLog = ErrorLog(this)
        errorLog.install()
        errorLog.markBoot("02:launcher_onCreate")
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
            depth = 16
            // 关闭硬件 MSAA（numSamples=2 在部分安卓 GPU/驱动上会导致 EGL 初始化失败或闪退）
            numSamples = 0
        }
        // 存档文件（保存到「下载/AI训练师」、用选文件窗口读取）
        val platform = AndroidPlatform(this, errorLog)
        errorLog.markBoot("03:before_initialize")
        initialize(withFrameProbe(AiTrainerGame(platform), filesDir), config)
        errorLog.markBoot("04:after_initialize")
        setApplicationLogger(errorLog.wrap(getApplicationLogger()))
    }
}
