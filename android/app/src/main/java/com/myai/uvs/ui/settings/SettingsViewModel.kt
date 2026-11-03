package com.myai.uvs.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myai.uvs.AppContainer
import com.myai.uvs.data.ApiException
import com.myai.uvs.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val hasKey: Boolean = false,
    val masked: String = "",
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val projectCount: Int = 0,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.settings.flow.collect { s -> _state.update { it.copy(settings = s) } }
        }
        refreshKey()
        viewModelScope.launch { _state.update { it.copy(projectCount = container.projects.count()) } }
    }

    private fun refreshKey() {
        _state.update {
            it.copy(
                hasKey = container.keyStore.hasKey(),
                masked = container.keyStore.masked(),
            )
        }
    }

    fun saveKey(raw: String) {
        viewModelScope.launch {
            container.keyStore.save(raw)
            refreshKey()
            _state.update {
                it.copy(
                    message = if (raw.isBlank()) "已清除 Key" else "Key 已加密保存",
                    error = null,
                )
            }
        }
    }

    fun verifyKey() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null, error = null) }
            val result = runCatching {
                withContext(Dispatchers.IO) { container.deepSeek.verifyKey() }
            }
            result.onSuccess {
                _state.update { it.copy(busy = false, message = "Key 有效，能连上 DeepSeek") }
            }.onFailure { e ->
                _state.update {
                    it.copy(busy = false, error = (e as? ApiException)?.message ?: e.message ?: "验证失败")
                }
            }
        }
    }

    fun setModel(model: String) {
        viewModelScope.launch { container.settings.setModel(model) }
    }

    fun setDefaultDuration(sec: Int) {
        viewModelScope.launch { container.settings.setDefaultDuration(sec.coerceIn(1, 120)) }
    }

    fun setDefaultPlatform(platform: String) {
        viewModelScope.launch { container.settings.setDefaultPlatform(platform) }
    }

    fun setDefaultAspect(aspect: String) {
        viewModelScope.launch { container.settings.setDefaultAspect(aspect) }
    }

    fun setIncludeTimeline(value: Boolean) {
        viewModelScope.launch { container.settings.setIncludeTimeline(value) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.projects.clearAll()
            container.draftStore.clear()
            _state.update { it.copy(projectCount = 0, message = "历史与草稿已清空") }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun consumeError() = _state.update { it.copy(error = null) }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container) }
        }
    }
}
