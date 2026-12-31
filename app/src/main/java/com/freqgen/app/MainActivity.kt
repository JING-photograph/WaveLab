package com.freqgen.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Sole Activity: system bars, launcher icon sync, and the Compose root. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        IconModeManager.sync(this)
        setContent {
            FreqGenApp()
        }
    }

    override fun onResume() {
        super.onResume()
        IconModeManager.sync(this)
    }

    override fun onStop() {
        super.onStop()
        AppSettings(this).savePlan(engine.plan.value)
        if (isChangingConfigurations) return
        if (!AppSettings(this).backgroundPlay) {
            Playback.stop(this)
        }
    }
}
