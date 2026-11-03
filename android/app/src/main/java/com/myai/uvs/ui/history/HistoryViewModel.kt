package com.myai.uvs.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myai.uvs.AppContainer
import com.myai.uvs.data.local.Project
import com.myai.uvs.data.local.SessionHolder
import com.myai.uvs.data.local.toProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val items: List<Project> = emptyList(),
    val query: String = "",
    val usedBytes: Long = 0L,
) {
    val filtered: List<Project>
        get() = if (query.isBlank()) {
            items
        } else {
            items.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.idea.contains(query, ignoreCase = true) ||
                    it.platform.contains(query, ignoreCase = true)
            }
        }
}

class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.projects.observeAll().collect { entities ->
                _state.update {
                    it.copy(
                        items = entities.map { e -> e.toProject() },
                        usedBytes = entities.sumOf { e -> e.uvsJson.toByteArray().size.toLong() },
                    )
                }
            }
        }
    }

    fun setQuery(value: String) = _state.update { it.copy(query = value) }

    fun delete(id: String) {
        viewModelScope.launch { container.projects.delete(id) }
    }

    fun rename(id: String, title: String) {
        viewModelScope.launch { container.projects.rename(id, title) }
    }

    fun open(project: Project): Boolean {
        val uvs = project.uvs ?: return false
        SessionHolder.put(
            SessionHolder.Loaded(
                projectId = project.id,
                uvs = uvs,
                idea = project.idea,
                durationSec = project.durationSec,
                aspectRatio = project.aspectRatio,
                platform = project.platform,
            ),
        )
        return true
    }

    fun bundleOf(project: Project): String? {
        val uvs = project.uvs ?: return null
        return com.myai.uvs.data.Transfer.buildExport(
            uvs,
            com.myai.uvs.data.ExportInput(project.idea, project.durationSec, project.aspectRatio, project.platform),
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(container) }
        }
    }
}
