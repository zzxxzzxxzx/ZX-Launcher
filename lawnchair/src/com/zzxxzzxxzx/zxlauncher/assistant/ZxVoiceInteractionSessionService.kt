package com.zzxxzzxxzx.zxlauncher.assistant

import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import androidx.annotation.Keep

@Keep
class ZxVoiceInteractionSessionService : VoiceInteractionSessionService() {

    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return ZxVoiceInteractionSession(this)
    }

    @Keep
    private class ZxVoiceInteractionSession(
        private val sessionContext: Context,
    ) : VoiceInteractionSession(sessionContext) {

        override fun onShow(args: Bundle?, showFlags: Int) {
            super.onShow(args, showFlags)
            CircleToSearchLauncher.launch(sessionContext)
            hide()
            finish()
        }
    }
}
