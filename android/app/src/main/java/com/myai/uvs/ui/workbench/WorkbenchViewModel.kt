package com.myai.uvs.ui.workbench

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myai.uvs.AppContainer
import com.myai.uvs.data.ApiException
import com.myai.uvs.data.AppJson
import com.myai.uvs.data.CompactJson
import com.myai.uvs.data.Draft
import com.myai.uvs.data.ExportInput
import com.myai.uvs.data.ImportResult
import com.myai.uvs.data.Issue
import com.myai.uvs.data.Labels
import com.myai.uvs.data.ParseOutcome
import com.myai.uvs.data.ParseResult
import com.myai.uvs.data.Platforms
import com.myai.uvs.data.PromptComposer
import com.myai.uvs.data.QaPair
import com.myai.uvs.data.StoryboardComposer
import com.myai.uvs.data.StoryboardRow
import com.myai.uvs.data.Transfer
import com.myai.uvs.data.UnknownItem
import com.myai.uvs.data.Uvs
import com.myai.uvs.data.local.SessionHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

enum class PromptLang { ZH, EN }

data class AskItem(val key: String, val text: String)

private fun parseUnknowns(raw: JsonElement?): List<UnknownItem> {
    val array = (raw as? JsonObject)?.get("unknowns") as? JsonArray ?: return emptyList()
    return array.mapNotNull { el ->
        runCatching { CompactJson.decodeFromJsonElement(UnknownItem.serializer(), el) }.getOrNull()
    }
}

data class WorkbenchUiState(
    val idea: String = "",
    val durationSec: Int = 5,
    val aspectRatio: String = "9:16",
    val platform: String = "muse",
    val loading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val outcome: ParseOutcome? = null,
    val qa: List<QaPair> = emptyList(),
    val answers: Map<String, String> = emptyMap(),
    val suggestions: Map<String, String> = emptyMap(),
    val includeTimeline: Boolean = true,
    val lang: PromptLang = PromptLang.ZH,
    val enText: String = "",
    val enSrc: String = "",
    val translating: Boolean = false,
    val saved: Boolean = false,
    val parsedParams: String = "",
) {
    val paramsKey: String get() = "$idea|$durationSec|$aspectRatio|$platform"

    val rawUvs: JsonElement? get() = outcome?.rawUvs

    val uvs: Uvs? get() = outcome?.let { if (it.valid) it.uvs else null }

    val prompt: String get() = uvs?.let { PromptComposer.compose(it, includeTimeline) } ?: ""

    val board: List<StoryboardRow> get() = uvs?.let { StoryboardComposer.rows(it) } ?: emptyList()

    val aUnknowns: List<UnknownItem> get() = parseUnknowns(rawUvs).filter { it.level == "A" }

    /** 需要用户确认的 A 级问题：模型提问 + 没被问题覆盖的 A 级未知项 */
    val askItems: List<AskItem>
        get() {
            val o = outcome ?: return emptyList()
            val list = o.questions.mapIndexed { i, q ->
                AskItem("q$i", q.question?.takeIf { it.isNotBlank() } ?: Labels.labelOf(q.field.orEmpty()))
            }.toMutableList()
            val covered = o.questions.mapNotNull { it.field?.split(".")?.first() }.toSet()
            aUnknowns.forEach { u ->
                val root = u.field.split(".").first()
                if (!covered.contains(root)) {
                    list += AskItem("a:${u.field}", "${Labels.labelOf(u.field)}：${u.reason.ifBlank { "还没确定" }}")
                }
            }
            return list
        }

    val bcUnknowns: List<UnknownItem>
        get() = (uvs?.unknowns ?: emptyList()).filter { it.level == "B" || it.level == "C" }

    val questionsPending: Boolean get() = askItems.isNotEmpty()

    val paramsStale: Boolean get() = outcome != null && parsedParams.isNotEmpty() && parsedParams != paramsKey

    val issues: List<Issue> get() = outcome?.issues ?: emptyList()
}

class WorkbenchViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(WorkbenchUiState())
    val state = _state.asStateFlow()

    private var persistJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = container.settings.current()
            val base = WorkbenchUiState(
                durationSec = settings.defaultDurationSec,
                aspectRatio = settings.defaultAspectRatio,
                platform = settings.defaultPlatform,
                includeTimeline = settings.includeTimeline,
            )
            val draft = container.draftStore.load()
            _state.value = if (draft != null) {
                base.copy(
                    idea = draft.idea,
                    durationSec = draft.durationSec,
                    aspectRatio = draft.aspectRatio,
                    platform = draft.platform,
                    outcome = draft.outcome,
                    qa = draft.qa,
                    answers = draft.answers,
                    suggestions = draft.suggestions,
                    includeTimeline = draft.includeTimeline,
                    parsedParams = draft.parsedParams,
                )
            } else {
                base
            }

            // 历史里点「继续编辑」时，把工程接过来
            SessionHolder.flow.collect { loaded ->
                if (loaded != null) {
                    SessionHolder.take()
                    applyLoaded(loaded)
                    persistNow()
                }
            }
        }
    }

    private fun applyLoaded(loaded: SessionHolder.Loaded) {
        val json = AppJson.encodeToJsonElement(Uvs.serializer(), loaded.uvs)
        _state.value = WorkbenchUiState(
            idea = loaded.idea,
            durationSec = loaded.durationSec,
            aspectRatio = loaded.aspectRatio,
            platform = loaded.platform,
            outcome = ParseOutcome(
                rawUvs = json,
                uvs = loaded.uvs,
                valid = true,
                issues = emptyList(),
                questions = emptyList(),
                repaired = false,
                model = "历史工程",
            ),
            includeTimeline = _state.value.includeTimeline,
            parsedParams = "${loaded.idea}|${loaded.durationSec}|${loaded.aspectRatio}|${loaded.platform}",
            notice = "已载入历史工程",
        )
    }

    fun setIdea(value: String) = update { it.copy(idea = value) }

    fun setDuration(value: Int) {
        val max = Platforms.maxDuration(_state.value.platform)
        update { it.copy(durationSec = value.coerceIn(1, max)) }
    }

    fun setAspect(value: String) = update { it.copy(aspectRatio = value) }

    fun setPlatform(value: String) {
        val limits = Platforms.limitsOf(value)
        update { cur ->
            cur.copy(
                platform = value,
                aspectRatio = if (limits != null && !limits.aspectRatios.contains(cur.aspectRatio)) {
                    limits.aspectRatios.first()
                } else {
                    cur.aspectRatio
                },
                durationSec = if (limits != null) cur.durationSec.coerceAtMost(limits.maxDurationSec) else cur.durationSec,
            )
        }
    }

    fun setIncludeTimeline(value: Boolean) = update { it.copy(includeTimeline = value) }

    fun setAnswer(key: String, value: String) = update { it.copy(answers = it.answers + (key to value)) }

    fun setSuggestion(field: String, value: String) = update { it.copy(suggestions = it.suggestions + (field to value)) }

    fun setLang(lang: PromptLang) {
        update { it.copy(lang = lang) }
        if (lang == PromptLang.EN) ensureEnglish()
    }

    fun parse() = parseWith(_state.value.idea, _state.value.qa)

    private fun parseWith(idea: String, history: List<QaPair>) {
        val snapshot = _state.value
        if (snapshot.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, notice = null) }
            val model = container.settings.current().model
            val result = container.parseUseCase.run(
                idea = idea,
                durationSec = snapshot.durationSec,
                aspectRatio = snapshot.aspectRatio,
                platform = snapshot.platform,
                qa = history.map { it.question to it.answer },
                model = model,
            )
            when (result) {
                is ParseResult.Error -> _state.update { it.copy(loading = false, error = result.message) }
                is ParseResult.Ok -> {
                    val outcome = result.outcome
                    val prefill = LinkedHashMap<String, String>()
                    parseUnknowns(outcome.rawUvs).forEach { u ->
                        prefill[u.field] = Labels.formatFieldValue(u.field, Labels.getByPath(outcome.rawUvs, u.field))
                    }
                    _state.update {
                        it.copy(
                            loading = false,
                            outcome = outcome,
                            error = null,
                            answers = emptyMap(),
                            suggestions = prefill,
                            parsedParams = "$idea|${snapshot.durationSec}|${snapshot.aspectRatio}|${snapshot.platform}",
                            enText = "",
                            enSrc = "",
                            lang = PromptLang.ZH,
                        )
                    }
                    persistNow()
                }
            }
        }
    }

    fun applyAnswers() {
        val current = _state.value
        if (current.outcome == null) return
        val entries = current.askItems.mapNotNull { item ->
            val answer = current.answers[item.key]?.trim().orEmpty()
            if (answer.isEmpty()) null else QaPair(item.text, answer)
        }
        if (entries.isEmpty()) return
        val next = current.qa + entries
        _state.update { it.copy(qa = next) }
        parseWith(current.idea, next)
    }

    fun applySuggestions() {
        val current = _state.value
        val entries = current.suggestions.entries
            .map { it.key to it.value.trim() }
            .filter { it.second.isNotEmpty() }
            .map { QaPair("${Labels.labelOf(it.first)} 请按这个描述填写", it.second) }
        if (entries.isEmpty()) return
        val next = current.qa + entries
        _state.update { it.copy(qa = next) }
        parseWith(current.idea, next)
    }

    fun clearQa() = update { it.copy(qa = emptyList()) }

    fun ensureEnglish() {
        val current = _state.value
        val prompt = current.prompt
        if (prompt.isEmpty() || current.translating) return
        if (current.enSrc == prompt && current.enText.isNotEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(translating = true, error = null) }
            val model = container.settings.current().model
            val result = runCatching {
                withContext(Dispatchers.IO) { container.deepSeek.translate(prompt, model) }
            }
            result.onSuccess { text ->
                _state.update { it.copy(translating = false, enText = text, enSrc = prompt) }
            }.onFailure { e ->
                _state.update {
                    it.copy(
                        translating = false,
                        error = (e as? ApiException)?.message ?: e.message ?: "翻译失败",
                    )
                }
            }
        }
    }

    fun saveToHistory() {
        val current = _state.value
        val uvs = current.uvs ?: return
        viewModelScope.launch {
            container.projects.save(
                uvs = uvs,
                idea = current.idea,
                durationSec = current.durationSec,
                aspectRatio = current.aspectRatio,
                platform = current.platform,
                valid = current.outcome?.valid == true,
            )
            _state.update { it.copy(saved = true, notice = "已保存到历史") }
            delay(1800)
            _state.update { it.copy(saved = false) }
        }
    }

    fun importJson(text: String) {
        when (val result = Transfer.importUVS(text)) {
            is ImportResult.Success -> {
                val json = AppJson.encodeToJsonElement(Uvs.serializer(), result.uvs)
                _state.update { cur ->
                    val idea = result.input?.idea ?: cur.idea
                    val duration = result.input?.durationSec ?: result.uvs.meta.durationSec
                    val aspect = result.input?.aspectRatio ?: result.uvs.meta.aspectRatio
                    val platform = result.input?.platform ?: result.uvs.meta.platform
                    cur.copy(
                        idea = idea,
                        durationSec = duration,
                        aspectRatio = aspect,
                        platform = platform,
                        outcome = ParseOutcome(json, result.uvs, true, emptyList(), emptyList(), false, "导入"),
                        error = null,
                        notice = result.warning ?: "已导入，提示词可以直接用",
                        parsedParams = "$idea|$duration|$aspect|$platform",
                        answers = emptyMap(),
                        suggestions = emptyMap(),
                        qa = emptyList(),
                        enText = "",
                        enSrc = "",
                    )
                }
                persistNow()
            }
            is ImportResult.Failure -> _state.update { it.copy(error = result.message) }
        }
    }

    fun exportBundle(): String? {
        val current = _state.value
        val uvs = current.uvs ?: return null
        return Transfer.buildExport(
            uvs,
            ExportInput(current.idea, current.durationSec, current.aspectRatio, current.platform),
        )
    }

    fun exportCsv(): String? {
        val uvs = _state.value.uvs ?: return null
        return Transfer.storyboardCSV(StoryboardComposer.rows(uvs))
    }

    fun clearAll() {
        viewModelScope.launch {
            val settings = container.settings.current()
            container.draftStore.clear()
            _state.value = WorkbenchUiState(
                durationSec = settings.defaultDurationSec,
                aspectRatio = settings.defaultAspectRatio,
                platform = settings.defaultPlatform,
                includeTimeline = settings.includeTimeline,
            )
        }
    }

    fun dismissError() = update { it.copy(error = null) }

    fun consumeNotice() = update { it.copy(notice = null) }

    private fun update(block: (WorkbenchUiState) -> WorkbenchUiState) {
        _state.update(block)
        schedulePersist()
    }

    /** 打字时不每次落盘，停手 350ms 再写，避免整份 UVS 反复序列化 */
    private fun schedulePersist() {
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(350)
            persist()
        }
    }

    private fun persistNow() {
        persistJob?.cancel()
        persist()
    }

    private fun persist() {
        val s = _state.value
        container.draftStore.save(
            Draft(
                idea = s.idea,
                durationSec = s.durationSec,
                aspectRatio = s.aspectRatio,
                platform = s.platform,
                outcome = s.outcome,
                qa = s.qa,
                answers = s.answers,
                suggestions = s.suggestions,
                includeTimeline = s.includeTimeline,
                parsedParams = s.parsedParams,
            ),
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { WorkbenchViewModel(container) }
        }
    }
}
