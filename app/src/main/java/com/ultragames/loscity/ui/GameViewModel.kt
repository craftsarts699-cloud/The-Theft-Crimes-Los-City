package com.ultragames.loscity.ui

import androidx.lifecycle.ViewModel
import com.ultragames.loscity.export.ApkInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GameUiState(
    val isLoading: Boolean = true,
    val loadProgress: Int = 0,
    val hasError: Boolean = false,
    val errorMessage: String = "",
    val isOnline: Boolean = true,
    val portraitPromptDismissed: Boolean = false,
    val reloadNonce: Int = 0,
    val apkDialogOpen: Boolean = false,
    val apkInfo: ApkInfo? = null,
    val apkBusy: Boolean = false,
    val apkProgress: Float = 0f,
    val apkStatusMessage: String? = null,
    val apkStatusIsError: Boolean = false
)

class GameViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun onLoadProgress(progress: Int) {
        val clamped = progress.coerceIn(0, 100)
        _uiState.update { state ->
            state.copy(
                loadProgress = clamped,
                isLoading = if (clamped >= 100) false else state.isLoading
            )
        }
    }

    fun onPageFinished() {
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                loadProgress = 100
            )
        }
    }

    fun onLoadError(message: String) {
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                hasError = true,
                errorMessage = message
            )
        }
    }

    fun retryLoad() {
        _uiState.update { state ->
            state.copy(
                isLoading = true,
                loadProgress = 0,
                hasError = false,
                errorMessage = "",
                reloadNonce = state.reloadNonce + 1
            )
        }
    }

    fun setNetworkStatus(isOnline: Boolean) {
        _uiState.update { it.copy(isOnline = isOnline) }
    }

    fun dismissPortraitPrompt() {
        _uiState.update { it.copy(portraitPromptDismissed = true) }
    }

    fun openApkDialog(info: ApkInfo) {
        _uiState.update {
            it.copy(
                apkDialogOpen = true,
                apkInfo = info,
                apkStatusMessage = null,
                apkStatusIsError = false,
                apkProgress = 0f
            )
        }
    }

    fun closeApkDialog() {
        _uiState.update {
            if (it.apkBusy) it else it.copy(apkDialogOpen = false, apkStatusMessage = null)
        }
    }

    fun setApkBusy(busy: Boolean, progress: Float = 0f) {
        _uiState.update {
            it.copy(
                apkBusy = busy,
                apkProgress = progress,
                apkStatusMessage = if (busy) null else it.apkStatusMessage,
                apkStatusIsError = if (busy) false else it.apkStatusIsError
            )
        }
    }

    fun updateApkProgress(progress: Float) {
        _uiState.update { it.copy(apkProgress = progress.coerceIn(0f, 1f)) }
    }

    fun setApkStatus(message: String, isError: Boolean) {
        _uiState.update {
            it.copy(
                apkBusy = false,
                apkProgress = if (isError) 0f else 1f,
                apkStatusMessage = message,
                apkStatusIsError = isError
            )
        }
    }
}
