package com.ybvr.ybvrquestdemoapp

import android.app.Application
import android.util.Log
import com.ybvr.sdk.common.AppConfig
import com.ybvr.sdk.common.LogLevel
import com.ybvr.sdk.common.SDKConfig
import com.ybvr.sdk.common.YbEnvironment
import com.ybvr.sdk.core.YbConfig

/**
 * Application entry point.
 *
 * [YbConfig.initialize] must be called exactly once, before any
 * player exists — `Application.onCreate` is the natural place. `createPlayer` awaits config
 * readiness internally, so the rest of the app never has to gate on it.
 *
 * The app has one entry point, [com.ybvr.ybvrquestdemoapp.immersive.ImmersiveActivity].
 */
class YbvrQuestDemoApp : Application() {

    override fun onCreate() {
        super.onCreate()

        YbConfig.initialize(
            this,
            SDKConfig(
                AppConfig(
                    appName = "android-sdk-demo-app",
                    environment = YbEnvironment.TEST,
                    logLevel = LogLevel.DEBUG,
                )
            )
        )
        Log.d(TAG, "YbConfig.initialize called; SDK state = ${YbConfig.state.value}")
    }

    companion object {
        private const val TAG = "YbvrQuestDemoApp"
    }
}
