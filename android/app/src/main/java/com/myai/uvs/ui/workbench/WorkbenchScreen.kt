package com.myai.uvs.ui.workbench

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.uvs.data.AppJson
import com.myai.uvs.data.Labels
import com.myai.uvs.data.Platforms
import com.myai.uvs.data.StoryboardComposer
import com.myai.uvs.data.Transfer
import com.myai.uvs.data.Uvs
import com.myai.uvs.data.UnknownItem
import com.myai.uvs.ui.common.LevelBadge
import com.myai.uvs.ui.common.SectionCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

@Composable
fun WorkbenchScreen(vm: WorkbenchViewModel, onOpenGlossary: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var confirmClear by remember { mutableStateOf(false) }
    var pendingJson by remember { mutableStateOf<String?>(null) }
    var pendingCsv by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3000)
            confirmClear = false
        }
    }
    LaunchedEffect(state.error) {
        state.error?.let {
            scope.launch { snackbar.showSnackbar(it) }
            vm.dismissError()
        }
    }
    LaunchedEffect(state.notice) {
        state.notice?.let {
            scope.launch { snackbar.showSnackbar(it) }
            vm.consumeNotice()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { readText(context, uri) }
                .onSuccess { vm.importJson(it) }
                .onFailure { e -> scope.launch { snackbar.showSnackbar("读不了这个文件：${e.message ?: "未知错误"}") } }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = pendingJson
        if (uri != null && text != null) {
            runCatching { writeText(context, uri, text) }
                .onSuccess { vm.consumeNotice() }
                .onFailure { e -> scope.launch { snackbar.showSnackbar("导出失败：${e.message ?: "未知错误"}") } }
        }
        pendingJson = null
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val text = pendingCsv
        if (uri != null && text != null) {
            runCatching { writeText(context, uri, text) }
                .onFailure { e -> scope.launch { snackbar.showSnackbar("导出失败：${e.message ?: "未知错误"}") } }
        }
        pendingCsv = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                WorkbenchHeader(
                    confirmClear = confirmClear,
                    onGlossary = onOpenGlossary,
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    onClear = {
                        if (confirmClear) {
                            vm.clearAll()
                            confirmClear = false
                        } else {
                            confirmClear = true
                        }
                    },
                )
            }

            item {
                OutlinedTextField(
                    value = state.idea,
                    onValueChange = vm::setIdea,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 10,
                    label = { Text("创意") },
                    placeholder = {
                        Text("例如：雨夜，一只橘猫在便利店窗后打瞌睡，镜头慢慢推近")
                    },
                    shape = RoundedCornerShape(16.dp),
                )
            }

            if (state.idea.isBlank()) {
                item { IdeaStarters(onPick = vm::setIdea) }
            }

            item {
                ParamsCard(
                    durationSec = state.durationSec,
                    aspectRatio = state.aspectRatio,
                    platform = state.platform,
                    maxDuration = Platforms.maxDuration(state.platform),
                    aspectOptions = Platforms.aspectOptions(state.platform),
                    onDuration = vm::setDuration,
                    onAspect = vm::setAspect,
                    onPlatform = vm::setPlatform,
                )
            }

            item {
                Button(
                    onClick = {
                        focus.clearFocus()
                        vm.parse()
                    },
                    enabled = !state.loading && state.idea.trim().length >= 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("解析中…")
                    } else {
                        Text("解析", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            if (state.qa.isNotEmpty()) {
                item { ConfirmedCard(state.qa.map { it.question to it.answer }, onClear = vm::clearQa) }
            }

            if (state.paramsStale) {
                item {
                    SectionCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        borderColor = Color.Transparent,
                    ) {
                        Text(
                            "参数改过了，下面还是上一次的结果。点「解析」按新参数重新生成。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            state.outcome?.let { outcome ->
                item {
                    AskSection(
                        items = state.askItems,
                        answers = state.answers,
                        loading = state.loading,
                        onAnswer = vm::setAnswer,
                        onApply = vm::applyAnswers,
                        summary = summaryOf(state.rawUvs),
                    )
                }

                if (state.bcUnknowns.isNotEmpty()) {
                    item {
                        SuggestionSection(
                            unknowns = state.bcUnknowns,
                            suggestions = state.suggestions,
                            loading = state.loading,
                            onChange = vm::setSuggestion,
                            onApply = vm::applySuggestions,
                        )
                    }
                }

                item {
                    ValidationSection(
                        valid = outcome.valid,
                        pending = state.askItems.isNotEmpty(),
                        issues = state.issues,
                        repaired = outcome.repaired,
                    )
                }

                val currentUvs = state.uvs
                if (currentUvs != null) {
                    item {
                        PromptSection(
                            prompt = state.prompt,
                            enText = state.enText,
                            enReady = state.enSrc == state.prompt && state.enText.isNotEmpty(),
                            lang = state.lang,
                            translating = state.translating,
                            includeTimeline = state.includeTimeline,
                            onLang = vm::setLang,
                            onIncludeTimeline = vm::setIncludeTimeline,
                            onCopy = {
                                val text = if (state.lang == PromptLang.EN && state.enText.isNotEmpty()) state.enText else state.prompt
                                clipboard.setText(AnnotatedString(text))
                                scope.launch { snackbar.showSnackbar("提示词已复制") }
                            },
                            onExport = {
                                pendingJson = vm.exportBundle()
                                exportJsonLauncher.launch(Transfer.exportFileName(currentUvs))
                            },
                        )
                    }

                    item {
                        StoryboardSection(
                            rows = StoryboardComposer.rows(currentUvs).map {
                                listOf(it.index.toString(), it.range, it.shot, it.action, it.camera, it.audio)
                            },
                            onExportCsv = {
                                pendingCsv = vm.exportCsv()
                                exportCsvLauncher.launch("storyboard-${System.currentTimeMillis()}.csv")
                            },
                            onShareCsv = {
                                val csv = vm.exportCsv()
                                if (csv != null) shareCsv(context, csv)
                            },
                            onGlossary = onOpenGlossary,
                        )
                    }

                    item {
                        PlatformSection(platform = state.platform)
                    }

                    item {
                        JsonSection(
                            uvs = currentUvs,
                            saved = state.saved,
                            onSave = vm::saveToHistory,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkbenchHeader(
    confirmClear: Boolean,
    onGlossary: () -> Unit,
    onImport: () -> Unit,
    onClear: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("工作台", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                "写下创意，拆成 UVS 结构。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onGlossary) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, "术语表", Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onImport) {
            Icon(Icons.Outlined.FileUpload, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("导入", style = MaterialTheme.typography.labelMedium)
        }
        TextButton(onClick = onClear) {
            Icon(
                Icons.Outlined.Delete,
                null,
                Modifier.size(16.dp),
                tint = if (confirmClear) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                if (confirmClear) "再点一次" else "清空",
                style = MaterialTheme.typography.labelMedium,
                color = if (confirmClear) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun IdeaStarters(onPick: (String) -> Unit) {
    val samples = listOf(
        "雨夜，一只橘猫在便利店窗后打瞌睡，镜头慢慢推近",
        "清晨四点的早点摊，老板娘掀开蒸笼，白汽涌上街灯",
        "海边公路，一辆深蓝色旅行车驶入隧道",
    )
    Column {
        Text(
            "没想好？点一个开局",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        samples.forEach { sample ->
            Surface(
                onClick = { onPick(sample) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                Text(
                    sample,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ParamsCard(
    durationSec: Int,
    aspectRatio: String,
    platform: String,
    maxDuration: Int,
    aspectOptions: List<String>,
    onDuration: (Int) -> Unit,
    onAspect: (String) -> Unit,
    onPlatform: (String) -> Unit,
) {
    SectionCard {
        Text("参数", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("muse" to "Muse", "generic" to "通用").forEach { (key, label) ->
                FilterChip(
                    selected = platform == key,
                    onClick = { onPlatform(key) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("画幅", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            aspectOptions.forEach { option ->
                FilterChip(
                    selected = aspectRatio == option,
                    onClick = { onAspect(option) },
                    label = { Text(option, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("时长", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "上限 $maxDuration 秒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            StepButton(Icons.Outlined.Remove, enabled = durationSec > 1) { onDuration(durationSec - 1) }
            Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                Text(
                    "$durationSec 秒",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            StepButton(Icons.Outlined.Add, enabled = durationSec < maxDuration) { onDuration(durationSec + 1) }
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.size(34.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                null,
                Modifier.size(18.dp),
                tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
private fun ConfirmedCard(items: List<Pair<String, String>>, onClear: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    SectionCard(
        title = "已确认信息（${items.size} 条，不会再问）",
        subtitle = if (expanded) null else "点开看看它记住了什么",
        titleTrailing = {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收起" else "展开", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) {
        AnimatedVisibility(expanded) {
            Column {
                items.forEach { (q, a) ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text(
                            "· $q",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "→ $a",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                TextButton(onClick = onClear) {
                    Text("清空这些回答", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private data class Summary(val subject: String, val action: String, val logline: String)

private fun summaryOf(raw: kotlinx.serialization.json.JsonElement?): Summary {
    val obj = raw as? JsonObject
    fun listField(name: String, key: String): String {
        val arr = obj?.get(name) as? JsonArray ?: return "—"
        val values = arr.mapNotNull { (it as? JsonObject)?.get(key)?.let { v -> (v as? JsonPrimitive)?.contentOrNull } }
        return values.joinToString(if (name == "subject") "；" else "，").ifEmpty { "—" }
    }
    val logline = (obj?.get("meta") as? JsonObject)?.get("logline")?.let { (it as? JsonPrimitive)?.contentOrNull }
    return Summary(
        subject = listField("subject", "description"),
        action = listField("action", "beat"),
        logline = logline?.takeIf { it.isNotBlank() } ?: "—",
    )
}

@Composable
private fun AskSection(
    items: List<AskItem>,
    answers: Map<String, String>,
    loading: Boolean,
    onAnswer: (String, String) -> Unit,
    onApply: () -> Unit,
    summary: Summary,
) {
    val pending = items.isNotEmpty()
    SectionCard(
        title = if (pending) "需要你确认（A 级）" else "A 级信息已齐全",
        subtitle = if (pending) "直接在下面填，填完点按钮，会自动合并并重新解析。" else "它这样理解你的创意，确认一下是不是你要的：",
        containerColor = if (pending) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        },
        borderColor = Color.Transparent,
    ) {
        if (pending) {
            items.forEach { item ->
                Text(item.text, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = answers[item.key].orEmpty(),
                    onValueChange = { onAnswer(item.key, it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("在这里回答…", style = MaterialTheme.typography.bodySmall) },
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(12.dp))
            }
            val answered = items.count { answers[it.key]?.isNotBlank() == true }
            Button(
                onClick = onApply,
                enabled = !loading && answered > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            ) {
                Text(if (loading) "重新解析中…" else "应用并重新解析（已填 $answered 项）")
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabeledLine("主体", summary.subject)
                LabeledLine("事件", summary.action)
                LabeledLine("概括", summary.logline)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "不对的话，改上面的创意或回答下面的建议，再解析一次。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LabeledLine(label: String, value: String) {
    Row {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(36.dp),
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SuggestionSection(
    unknowns: List<UnknownItem>,
    suggestions: Map<String, String>,
    loading: Boolean,
    onChange: (String, String) -> Unit,
    onApply: () -> Unit,
) {
    SectionCard(
        title = "模型替你猜的（B / C 级，可以改）",
        subtitle = "这些是它自己填的，不是你要求的。改完点按钮写回结构。",
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        unknowns.forEach { u ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                LevelBadge(u.level, MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(6.dp))
                Text(Labels.labelOf(u.field), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                u.reason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = suggestions[u.field].orEmpty(),
                onValueChange = { onChange(u.field, it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("留空表示删掉这一项", style = MaterialTheme.typography.bodySmall) },
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = onApply,
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
        ) {
            Text(if (loading) "重新解析中…" else "应用这些值并重新解析")
        }
    }
}

@Composable
private fun ValidationSection(
    valid: Boolean,
    pending: Boolean,
    issues: List<com.myai.uvs.data.Issue>,
    repaired: Boolean,
) {
    SectionCard(title = "校验") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val (text, color) = when {
                valid -> "通过" to MaterialTheme.colorScheme.primary
                pending -> "待确认" to MaterialTheme.colorScheme.secondary
                else -> "${issues.size} 个问题" to MaterialTheme.colorScheme.error
            }
            Text(text, style = MaterialTheme.typography.titleSmall, color = color)
            if (repaired) {
                Spacer(Modifier.width(8.dp))
                LevelBadge("已自动修一次", MaterialTheme.colorScheme.tertiary)
            }
        }
        if (issues.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            issues.forEach { issue ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            issue.code,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        issue.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PromptSection(
    prompt: String,
    enText: String,
    enReady: Boolean,
    lang: PromptLang,
    translating: Boolean,
    includeTimeline: Boolean,
    onLang: (PromptLang) -> Unit,
    onIncludeTimeline: (Boolean) -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    SectionCard(
        title = "提示词（可直接粘贴）",
        titleTrailing = { Text("含分镜", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = includeTimeline,
                onCheckedChange = onIncludeTimeline,
                modifier = Modifier.height(28.dp),
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.weight(1f))
            FilterChip(
                selected = lang == PromptLang.ZH,
                onClick = { onLang(PromptLang.ZH) },
                label = { Text("中文", style = MaterialTheme.typography.labelSmall) },
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(Modifier.width(6.dp))
            FilterChip(
                selected = lang == PromptLang.EN,
                onClick = { onLang(PromptLang.EN) },
                label = { Text("英文", style = MaterialTheme.typography.labelSmall) },
                shape = RoundedCornerShape(8.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SelectionContainer {
                Text(
                    text = when {
                        lang == PromptLang.ZH -> prompt
                        enReady -> enText
                        translating -> "正在翻译…"
                        else -> "点「英文」生成译文"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    onCopy()
                    copied = true
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (copied) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy, null, Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "已复制" else "复制", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onExport) {
                Icon(Icons.Outlined.FileDownload, null, Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("导出 JSON", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun StoryboardSection(
    rows: List<List<String?>>,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onGlossary: () -> Unit,
) {
    SectionCard(
        title = "分镜时间轴",
        titleTrailing = {
            Row {
                IconButton(onClick = onExportCsv) {
                    Icon(Icons.Outlined.FileDownload, "导出 CSV", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onShareCsv) {
                    Icon(Icons.Outlined.Share, "分享 CSV", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
    ) {
        rows.forEachIndexed { index, row ->
            Row(Modifier.padding(vertical = 8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(22.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            row[0].orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        row[1].orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(row[2].orEmpty(), style = MaterialTheme.typography.bodySmall)
                    val extra = listOfNotNull(row[4], row[5]).filter { it.isNotBlank() }
                    if (extra.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            extra.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (index != rows.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onGlossary, contentPadding = PaddingValues(0.dp)) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Text("英文术语看不懂？", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PlatformSection(platform: String) {
    var expanded by remember { mutableStateOf(false) }
    val info = Platforms.info(platform)
    SectionCard(
        title = "${info.name} · 适配说明",
        subtitle = info.updatedAt?.let { "实测于 $it" },
        titleTrailing = {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收起" else "展开", style = MaterialTheme.typography.labelMedium)
            }
        },
    ) {
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                info.notes.forEach { note ->
                    Row {
                        Text(
                            note.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(84.dp),
                        )
                        Text(note.value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun JsonSection(uvs: Uvs, saved: Boolean, onSave: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val json = remember(uvs) {
        AppJson.encodeToString(kotlinx.serialization.json.JsonElement.serializer(), AppJson.encodeToJsonElement(Uvs.serializer(), uvs))
    }
    SectionCard(
        title = "UVS JSON",
        titleTrailing = {
            TextButton(onClick = onSave) {
                Text(
                    if (saved) "已保存" else "保存到历史",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
            Text(if (expanded) "收起完整结构" else "展开完整结构", style = MaterialTheme.typography.labelMedium)
        }
        AnimatedVisibility(expanded) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    json,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                )
            }
        }
    }
}

private fun writeText(context: Context, uri: Uri, text: String) {
    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
        out.write(text.toByteArray(Charsets.UTF_8))
    } ?: error("打不开目标文件")
}

private fun readText(context: Context, uri: Uri): String =
    context.contentResolver.openInputStream(uri)?.use { input ->
        input.bufferedReader(Charsets.UTF_8).readText()
    } ?: error("读不到文件内容")

private fun shareCsv(context: Context, csv: String) {
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "storyboard-${System.currentTimeMillis()}.csv")
    file.writeText(csv, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "分享分镜 CSV"))
}
