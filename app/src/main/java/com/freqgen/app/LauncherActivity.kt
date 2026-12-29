package com.freqgen.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Invisible trampoline behind the three launcher activity-aliases.
 * It opens MainActivity as the root of a fresh task, so the alias that was
 * used for launching can later be disabled without killing the user's task.
 */
class LauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }
}
