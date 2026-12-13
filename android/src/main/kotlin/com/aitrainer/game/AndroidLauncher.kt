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
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
            depth = 16
            numSamples = 2
        }
        // 存档文件（保存到「下载/AI训练师」、用选文件窗口读取）
        val platform = AndroidPlatform(this, errorLog)
        initialize(AiTrainerGame(platform), config)
        setApplicationLogger(errorLog.wrap(getApplicationLogger()))
    }
}
