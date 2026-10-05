package com.ybvr.ybvrquestdemoapp

import android.app.Application
import android.util.Log
import com.ybvr.sdk.common.AppConfig
import com.ybvr.sdk.common.LogLevel
import com.ybvr.sdk.common.SDKConfig
import com.ybvr.sdk.core.YbConfig

/**
 * Application entry point.
 *
 * Per the SDK usage guide (§3), [YbConfig.initialize] must be called exactly once, before any
 * player exists — `Application.onCreate` is the natural place. `createPlayer` awaits config
 * readiness internally, so the rest of the app never has to gate on it.
 *
 * Both entry points — the 2D [MainActivity] and the immersive
 * [com.ybvr.ybvrquestdemoapp.immersive.ImmersiveActivity] — run in this one process, so this one
 * initialisation covers both.
 */
class YbvrQuestDemoApp : Application() {

    override fun onCreate() {
        super.onCreate()

        YbConfig.initialize(
            this,
            SDKConfig(
                AppConfig(
                    appName = "android-sdk-quest-demo-app",
                    configEntryPoint = CONFIG_ENTRY_POINT,
                    logLevel = LogLevel.DEBUG,
                    // Pre-fetched remote config: the SDK applies this synchronously and becomes
                    // Ready without a network round-trip, so createPlayer never waits on the
                    // (placeholder) configEntryPoint. Replace CONFIG_ENTRY_POINT with the real
                    // YBVR config URL and drop configJson to use live remote configuration.
                    configJson = "{}",
                )
            )
        )
        Log.d(TAG, "YbConfig.initialize called; SDK state = ${YbConfig.state.value}")
    }

    companion object {
        private const val TAG = "YbvrQuestDemoApp"

        /**
         * URL of the remote JSON configuration document for the YBVR SDK.
         *
         * TODO: point this at the real YBVR config entry point for this app/environment.
         * The content list does not depend on remote config — it loads the bundled
         * `res/raw/videos.json` — so an unreachable endpoint here is harmless to the list.
         */
        private const val CONFIG_ENTRY_POINT = "https://config.example.com/ybvr-config.json"
    }
}
