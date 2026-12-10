package com.zzxxzzxxzx.zxlauncher.assistant

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

        private val mainHandler = Handler(Looper.getMainLooper())

        override fun onShow(args: Bundle?, showFlags: Int) {
            super.onShow(args, showFlags)
            CircleToSearchLauncher.launch(sessionContext) { intent ->
                runCatching {
                    startAssistantActivity(intent)
                }.getOrElse {
                    sessionContext.startActivity(intent)
                }
            }
            mainHandler.post {
                runCatching {
                    hide()
                    finish()
                }
            }
        }
    }
}
