package io.github.itsmikefan.profit.update

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.BuildConfig
import kotlinx.coroutines.launch

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val release: Release) : UpdateStatus
    data class Downloading(val release: Release, val progress: Float) : UpdateStatus
    data class Failed(val message: String) : UpdateStatus
}

class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    var status by mutableStateOf<UpdateStatus>(UpdateStatus.Idle)
        private set

    /** True when the launch check found an update the user has not dismissed yet. */
    var showPrompt by mutableStateOf(false)
        private set

    /** Debug builds have a different app id, so they never self-update. */
    val enabled = !BuildConfig.DEBUG

    init {
        if (enabled) check(prompt = true)
    }

    fun check(prompt: Boolean = false) {
        if (!enabled || status is UpdateStatus.Checking || status is UpdateStatus.Downloading) return
        status = UpdateStatus.Checking
        viewModelScope.launch {
            status = try {
                val latest = Updates.fetchLatest()
                if (latest != null && latest.versionCode > BuildConfig.VERSION_CODE) {
                    if (prompt) showPrompt = true
                    UpdateStatus.Available(latest)
                } else {
                    UpdateStatus.UpToDate
                }
            } catch (e: Exception) {
                // A silent launch check stays quiet offline; a manual check shows the error.
                if (prompt) UpdateStatus.Idle else UpdateStatus.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun dismissPrompt() {
        showPrompt = false
    }

    fun update(release: Release) {
        val app = getApplication<Application>()
        if (!Updates.canInstall(app)) {
            Updates.openInstallPermissionSettings(app)
            return
        }
        if (status is UpdateStatus.Downloading) return
        status = UpdateStatus.Downloading(release, 0f)
        viewModelScope.launch {
            try {
                val apk = Updates.download(app, release) { p -> status = UpdateStatus.Downloading(release, p) }
                status = UpdateStatus.Available(release)
                showPrompt = false
                Updates.install(app, apk)
            } catch (e: Exception) {
                status = UpdateStatus.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }
}
