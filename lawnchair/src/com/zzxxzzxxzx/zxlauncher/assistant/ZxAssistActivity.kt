package com.zzxxzzxxzx.zxlauncher.assistant

import android.app.Activity
import android.os.Bundle
import androidx.annotation.Keep

/**
 * Transparent Assist activity handling [android.content.Intent.ACTION_ASSIST]
 * when ZX Launcher is selected as the system Digital Assistant app.
 */
@Keep
class ZxAssistActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CircleToSearchLauncher.launch(this)
        finish()
    }
}
