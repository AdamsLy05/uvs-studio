package com.myai.uvs.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.uvs.data.DeepSeekClient
import com.myai.uvs.ui.common.LevelBadge
import com.myai.uvs.ui.common.SectionCard
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(vm: SettingsViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var keyInput by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var savedFlash by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            savedFlash = true
            vm.consumeMessage()
            delay(1800)
            savedFlash = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("设置", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Key 只存在这台手机上，加密后写入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(
                title = "DeepSeek API Key",
                titleTrailing = {
                    if (state.hasKey) LevelBadge("已保存", MaterialTheme.colorScheme.primary)
                    else LevelBadge("未设置", MaterialTheme.colorScheme.error)
                },
            ) {
                if (state.hasKey) {
                    Text(
                        "当前：${state.masked}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("粘贴 sk- 开头的 Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            vm.saveKey(keyInput)
                            keyInput = ""
                        },
                        enabled = keyInput.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.Check, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("保存")
                    }
                    TextButton(onClick = { vm.verifyKey() }, enabled = state.hasKey && !state.busy) {
                        if (state.busy) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("验证连接")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { vm.saveKey("") }, enabled = state.hasKey) {
                        Text("清除", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (savedFlash) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "已生效",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (state.error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    LaunchedEffect(state.error) { vm.consumeError() }
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Icon(
                        Icons.Outlined.Info,
                        null,
                        Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "不硬编码进 APK；Keystore 托管密钥加密落盘；日志里不会出现 Key。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionCard(title = "模型", subtitle = "deepseek-chat 快且便宜；reasoner 会先想再答，更慢。") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeepSeekClient.MODELS.forEach { model ->
                        FilterChip(
                            selected = state.settings.model == model,
                            onClick = { vm.setModel(model) },
                            label = { Text(model, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(9.dp),
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "新工程的默认值") {
                Text("平台", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("muse" to "Muse", "generic" to "通用").forEach { (key, label) ->
                        FilterChip(
                            selected = state.settings.defaultPlatform == key,
                            onClick = { vm.setDefaultPlatform(key) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(9.dp),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("时长", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton(Icons.Outlined.Remove, state.settings.defaultDurationSec > 1) {
                        vm.setDefaultDuration(state.settings.defaultDurationSec - 1)
                    }
                    Box(Modifier.width(60.dp), contentAlignment = Alignment.Center) {
                        Text("${state.settings.defaultDurationSec} 秒", style = MaterialTheme.typography.titleSmall)
                    }
                    StepButton(Icons.Outlined.Add, state.settings.defaultDurationSec < 120) {
                        vm.setDefaultDuration(state.settings.defaultDurationSec + 1)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("提示词默认含分镜", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "关掉后只输出主体、动作、镜头这些描述",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.settings.includeTimeline,
                        onCheckedChange = vm::setIncludeTimeline,
                    )
                }
            }
        }

        item {
            SectionCard(
                title = "数据",
                subtitle = "历史存在本机 Room 数据库，不联网也能翻。",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${state.projectCount} 个历史工程", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "清空只删本机记录，不影响已导出的 JSON。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { confirmClear = true }) {
                        Text("清空", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            SectionCard(title = "关于") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("UVS Studio 1.0.0 · 自用版", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "创意 → UVS 结构 → 提示词 / 分镜 / 平台适配。除了「解析」和「翻译」，其余全部离线。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "解析直连 https://api.deepseek.com/chat/completions（response_format=json_object），不经过任何中转服务器。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空历史与草稿？") },
            text = { Text("这一步不可撤销。需要留档的话，先在历史里导出 JSON。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    confirmClear = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(32.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}
