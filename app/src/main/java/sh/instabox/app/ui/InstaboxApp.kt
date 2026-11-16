package sh.instabox.app.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sh.instabox.app.data.Machine

@Composable
fun InstaboxApp(viewModel: InstaboxViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state.apiKey == null) {
        LoginScreen(
            state = state,
            onConnect = { key -> viewModel.connect(key) },
        )
    } else {
        MachineScreen(
            state = state,
            onRefresh = { viewModel.refresh() },
            onLogout = { viewModel.logout() },
            onAction = { machine, action ->
                when (action) {
                    "start" -> viewModel.start(machine)
                    "suspend" -> viewModel.pause(machine)
                    "resume" -> viewModel.resume(machine)
                    "stop" -> viewModel.stop(machine)
                }
            },
            onCreate = { name, template -> viewModel.create(name, template) },
            onDelete = { machine -> viewModel.delete(machine) },
            onDismissError = { viewModel.dismissError() },
        )
    }
}

@Composable
private fun LoginScreen(
    state: UiState,
    onConnect: (String) -> Unit,
) {
    var apiKey by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "InstaBox",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "每台云机器，一个独立的 Linux",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(36.dp))

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key") },
                placeholder = { Text("ibk_…") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { onConnect(apiKey) },
                enabled = !state.loading && apiKey.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("连接")
                }
            }

            state.error?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = {
                    uriHandler.openUri("https://dashboard.instabox.sh/dashboard/api-keys")
                },
            ) {
                Text("获取 API Key")
            }
            Text(
                text = "需要 machines:read / write / delete 权限",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MachineScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onAction: (Machine, String) -> Unit,
    onCreate: (String, String) -> Unit,
    onDelete: (Machine) -> Unit,
    onDismissError: () -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Machine?>(null) }
    val busy = state.operation != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("InstaBox", fontWeight = FontWeight.SemiBold)
                        state.me?.login?.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "@$it",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    TextButton(
                        onClick = onRefresh,
                        enabled = !state.refreshing,
                    ) {
                        Text(if (state.refreshing) "刷新中…" else "刷新")
                    }
                    TextButton(onClick = onLogout, enabled = !busy) {
                        Text("退出")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showCreate = true }) {
                Text("新建机器")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            state.operation?.let { operation ->
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = operation,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.error?.let { message ->
                ErrorBanner(message = message, onDismiss = onDismissError)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    (state.loading || state.refreshing || state.operation != null) &&
                        state.machines.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    state.machines.isEmpty() -> {
                        EmptyState()
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.machines, key = { it.id }) { machine ->
                                MachineCard(
                                    machine = machine,
                                    busy = busy,
                                    onAction = onAction,
                                    onDelete = { pendingDelete = machine },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateMachineDialog(
            busy = busy,
            onDismiss = { showCreate = false },
            onCreate = { name, template ->
                showCreate = false
                onCreate(name, template)
            },
        )
    }

    pendingDelete?.let { machine ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除 ${machine.name}？") },
            text = { Text("机器及其文件将被永久删除，快照会保留。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDelete(machine)
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "还没有机器",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "点击右下角创建第一台",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onDismiss) {
                Text("关闭", color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun MachineCard(
    machine: Machine,
    busy: Boolean,
    onAction: (Machine, String) -> Unit,
    onDelete: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = machine.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = machine.id,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StateBadge(machine.state, machine.runtime?.ready == true)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                machine.spec?.let { spec ->
                    Text(
                        text = "${spec.vcpus} vCPU · ${spec.memMiB / 1024} GiB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                machine.autoSuspendAfterSeconds?.let { seconds ->
                    Text(
                        text = if (seconds == 0) {
                            "空闲不暂停"
                        } else {
                            "空闲 ${seconds / 60} 分钟后暂停"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                machine.lastError?.let { error ->
                    Text(
                        text = "${error.code}: ${error.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (machine.isTransitional) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (machine.state) {
                    "running" -> {
                        OutlinedButton(
                            onClick = { onAction(machine, "suspend") },
                            enabled = !busy,
                        ) {
                            Text("暂停")
                        }
                        OutlinedButton(
                            onClick = { onAction(machine, "stop") },
                            enabled = !busy,
                        ) {
                            Text("停止")
                        }
                    }

                    "suspended" -> {
                        Button(
                            onClick = { onAction(machine, "resume") },
                            enabled = !busy,
                        ) {
                            Text("恢复")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            enabled = !busy,
                        ) {
                            Text("删除")
                        }
                    }

                    "stopped", "error" -> {
                        Button(
                            onClick = { onAction(machine, "start") },
                            enabled = !busy,
                        ) {
                            Text("启动")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            enabled = !busy,
                        ) {
                            Text("删除")
                        }
                    }

                    else -> {
                        OutlinedButton(
                            onClick = onDelete,
                            enabled = !busy && !machine.isTransitional,
                        ) {
                            Text("删除")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StateBadge(state: String, ready: Boolean) {
    val label = when (state) {
        "running" -> if (ready) "运行中" else "启动中"
        "suspended" -> "已暂停"
        "stopped" -> "已停止"
        "error" -> "错误"
        "creating" -> "创建中"
        "starting" -> "启动中"
        "stopping" -> "停止中"
        "suspending" -> "暂停中"
        "resuming" -> "恢复中"
        "deleting" -> "删除中"
        else -> state
    }
    val color = when (state) {
        "running" -> MaterialTheme.colorScheme.secondary
        "error" -> MaterialTheme.colorScheme.error
        "stopped" -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        color = color.copy(alpha = 0.15f),
        shape = CircleShape,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = color,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun CreateMachineDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var template by rememberSaveable { mutableStateOf("agent-browser") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建机器") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { value ->
                        name = value.filter {
                            it in 'a'..'z' || it in '0'..'9' || it == '-'
                        }.trimStart('-').take(63)
                    },
                    label = { Text("名称（可选）") },
                    placeholder = { Text("box-dev") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("模板", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TemplateChip(
                        id = "agent-browser",
                        label = "浏览器",
                        selected = template,
                        onSelect = { template = it },
                    )
                    TemplateChip(
                        id = "android",
                        label = "Android",
                        selected = template,
                        onSelect = { template = it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TemplateChip(
                        id = "omarchy",
                        label = "Omarchy",
                        selected = template,
                        onSelect = { template = it },
                    )
                    TemplateChip(
                        id = "ci",
                        label = "CI",
                        selected = template,
                        onSelect = { template = it },
                    )
                }

                Text(
                    text = "默认 4 vCPU / 8 GiB，创建后自动启动。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.trim(), template) },
                enabled = !busy,
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
private fun TemplateChip(
    id: String,
    label: String,
    selected: String,
    onSelect: (String) -> Unit,
) {
    FilterChip(
        selected = selected == id,
        onClick = { onSelect(id) },
        label = { Text(label) },
    )
}
