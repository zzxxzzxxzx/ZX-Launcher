package app.lawnchair.backup.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.lawnchair.backup.LawnchairBackup
import com.zzxxzzxxzx.zxlauncher.backup.ZxBackupWrongPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface RestoreBackupUiState {
    val isLoading: Boolean

    data class Success(val backup: LawnchairBackup) : RestoreBackupUiState {
        override val isLoading: Boolean = false
    }

    data class PasswordRequired(
        val wrongPassword: Boolean = false,
        val unlocking: Boolean = false,
    ) : RestoreBackupUiState {
        override val isLoading: Boolean = unlocking
    }

    data object Loading : RestoreBackupUiState {
        override val isLoading: Boolean = true
    }

    data object Error : RestoreBackupUiState {
        override val isLoading: Boolean = false
    }
}

private data class RestoreBackupViewModelState(
    val backup: LawnchairBackup? = null,
    val passwordRequired: Boolean = false,
    val wrongPassword: Boolean = false,
    val unlocking: Boolean = false,
    val hasError: Boolean = false,
) {
    fun toUiState(): RestoreBackupUiState = when {
        hasError -> RestoreBackupUiState.Error
        backup != null -> RestoreBackupUiState.Success(backup)
        passwordRequired -> RestoreBackupUiState.PasswordRequired(
            wrongPassword = wrongPassword,
            unlocking = unlocking,
        )
        else -> RestoreBackupUiState.Loading
    }
}

class RestoreBackupViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private var initialized = false
    private lateinit var backupUri: Uri

    private val viewModelState = MutableStateFlow(RestoreBackupViewModelState())
    val uiState = viewModelState
        .map { it.toUiState() }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            viewModelState.value.toUiState(),
        )

    val backupContents = savedStateHandle.getStateFlow("contents", 0)

    fun init(backupUri: Uri) {
        if (initialized) return
        initialized = true
        this.backupUri = backupUri
        viewModelScope.launch {
            try {
                val isEncrypted = withContext(Dispatchers.IO) {
                    LawnchairBackup.isEncrypted(getApplication(), backupUri)
                }
                if (isEncrypted) {
                    viewModelState.update { it.copy(passwordRequired = true, wrongPassword = false) }
                    return@launch
                }
                val backup = LawnchairBackup(getApplication(), backupUri)
                backup.readInfoAndPreview()
                setBackupContents(backup.info.contents)
                viewModelState.update { it.copy(backup = backup) }
            } catch (t: Throwable) {
                Log.e("RestoreBackupViewModel", "failed to parse backup", t)
                viewModelState.update { it.copy(hasError = true) }
            }
        }
    }

    fun unlockWithPassword(password: String) {
        if (!initialized || password.isEmpty() || viewModelState.value.unlocking) return
        viewModelScope.launch {
            viewModelState.update { it.copy(unlocking = true, wrongPassword = false) }
            try {
                val backup = LawnchairBackup(getApplication(), backupUri, password = password)
                backup.readInfoAndPreview()
                setBackupContents(backup.info.contents)
                viewModelState.update {
                    it.copy(
                        backup = backup,
                        passwordRequired = false,
                        wrongPassword = false,
                        unlocking = false,
                    )
                }
            } catch (_: ZxBackupWrongPasswordException) {
                viewModelState.update {
                    it.copy(
                        passwordRequired = true,
                        wrongPassword = true,
                        unlocking = false,
                    )
                }
            } catch (t: Throwable) {
                Log.e("RestoreBackupViewModel", "failed to decrypt/parse backup", t)
                viewModelState.update { it.copy(hasError = true, unlocking = false) }
            }
        }
    }

    fun clearWrongPassword() {
        if (viewModelState.value.wrongPassword) {
            viewModelState.update { it.copy(wrongPassword = false) }
        }
    }

    fun setBackupContents(contents: Int) {
        savedStateHandle["contents"] = contents
    }

    override fun onCleared() {
        super.onCleared()
        viewModelState.value.backup?.clearCache()
    }
}
