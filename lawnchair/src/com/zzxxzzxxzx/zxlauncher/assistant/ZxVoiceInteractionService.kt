package com.zzxxzzxxzx.zxlauncher.assistant

import android.service.voice.VoiceInteractionService
import androidx.annotation.Keep

/**
 * Registers ZX Launcher as an eligible Android Default Digital Assistant
 * so long-pressing the Home button from any screen triggers Circle to Search.
 */
@Keep
class ZxVoiceInteractionService : VoiceInteractionService()
