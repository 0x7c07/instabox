package sh.instabox.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import sh.instabox.app.data.Desktop
import sh.instabox.app.data.Machine
import sh.instabox.app.data.MachineSpec
import sh.instabox.app.data.PublicPort
import sh.instabox.app.data.Snapshot

@Composable
fun InstaboxApp(viewModel: InstaboxViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAgentsAnywhere by rememberSaveable { mutableStateOf(false) }
    val stateHolder = rememberSaveableStateHolder()

    if (showAgentsAnywhere) {
        AgentsAnywhereScreen(onBack = { showAgentsAnywhere = false })
        return
    }

    stateHolder.SaveableStateProvider("main") {
        InstaboxContent(
            state = state,
            viewModel = viewModel,
            onOpenAgentsAnywhere = { showAgentsAnywhere = true },
        )
    }
}

@Composable
private fun InstaboxContent(
    state: UiState,
    viewModel: InstaboxViewModel,
    onOpenAgentsAnywhere: () -> Unit,
) {
    if (state.apiKey == null) {
        LoginScreen(
            state = state,
            onConnect = { key -> viewModel.connect(key) },
            onOpenAgentsAnywhere = onOpenAgentsAnywhere,
        )
        return
    }

    val detail = state.detail
    if (detail != null) {
        BackHandler { viewModel.closeMachine() }
        MachineDetailScreen(
            state = state,
            machine = detail,
            onBack = { viewModel.closeMachine() },
            onRefresh = { viewModel.refresh() },
            onAction = { machine, action ->
                when (action) {
                    "start" -> viewModel.start(machine)
                    "suspend" -> viewModel.pause(machine)
                    "resume" -> viewModel.resume(machine)
                    "stop" -> viewModel.stop(machine)
                }
            },
            onDelete = { viewModel.delete(it) },
            onRun = { command, cwd -> viewModel.runCommand(command, cwd) },
            onPublishPort = { port, name, isPrivate ->
                viewModel.publishPort(port, name, isPrivate)
            },
            onUnpublishPort = { viewModel.unpublishPort(it) },
            onDesktop = { viewModel.desktopAction(it) },
            onDesktopLink = { viewModel.fetchDesktopLink() },
            onSshToken = { viewModel.issueSshToken() },
            onSaveSnapshot = { name, rootOnly ->
                viewModel.createSnapshot(name, rootOnly)
            },
            onRestore = { viewModel.restore(it) },
            onDismissError = { viewModel.dismissError() },
            onDismissNotice = { viewModel.dismissNotice() },
        )
    } else {
        HomeScreen(
            state = state,
            onRefresh = { viewModel.refresh() },
            onLogout = { viewModel.logout() },
            onOpenAgentsAnywhere = onOpenAgentsAnywhere,
            onOpenMachine = { viewModel.openMachine(it) },
            onAction = { machine, action ->
                when (action) {
                    "start" -> viewModel.start(machine)
                    "suspend" -> viewModel.pause(machine)
                    "resume" -> viewModel.resume(machine)
                    "stop" -> viewModel.stop(machine)
                }
            },
            onCreate = { viewModel.create(it) },
            onDeleteMachine = { viewModel.delete(it) },
            onDeleteSnapshot = { viewModel.deleteSnapshot(it) },
            onDismissError = { viewModel.dismissError() },
            onDismissNotice = { viewModel.dismissNotice() },
        )
    }
}

@Composable
private fun LoginScreen(
    state: UiState,
    onConnect: (String) -> Unit,
    onOpenAgentsAnywhere: () -> Unit,
) {
    var apiKey by rememberSaveable { mutableStateOf("") }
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
                text = "建议授予 machines、images 读写权限",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenAgentsAnywhere) {
                Text("Agents Anywhere")
            }
            Text(
                text = "远程管理 AI Agent 会话（原生客户端，支持配对、对话与审批）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onOpenAgentsAnywhere: () -> Unit,
    onOpenMachine: (Machine) -> Unit,
    onAction: (Machine, String) -> Unit,
    onCreate: (CreateRequest) -> Unit,
    onDeleteMachine: (Machine) -> Unit,
    onDeleteSnapshot: (Snapshot) -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var createFromSnapshot by remember { mutableStateOf<Snapshot?>(null) }
    var pendingMachineDelete by remember { mutableStateOf<Machine?>(null) }
    var pendingSnapshotDelete by remember { mutableStateOf<Snapshot?>(null) }
    val mutationBusy = state.operation != null || state.detailBusy != null
    val busy = state.refreshing || mutationBusy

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
                        enabled = !busy,
                    ) {
                        Text(if (state.refreshing) "刷新中…" else "刷新")
                    }
                    TextButton(onClick = onLogout, enabled = !mutationBusy) {
                        Text("退出")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    createFromSnapshot = null
                    showCreate = true
                },
            ) {
                Text("新建机器")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text("机器 (${state.machines.size})") },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("快照 (${state.snapshots.size})") },
                )
                Tab(
                    selected = false,
                    onClick = onOpenAgentsAnywhere,
                    text = {
                        Text(
                            text = "Agents Anywhere",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                )
            }

            StatusBanners(
                state = state,
                onDismissError = onDismissError,
                onDismissNotice = onDismissNotice,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    (state.loading || state.refreshing) && state.machines.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    tab == 0 && state.machines.isEmpty() -> {
                        EmptyState(
                            title = "还没有机器",
                            subtitle = "点击右下角创建第一台",
                        )
                    }

                    tab == 1 && state.snapshots.isEmpty() -> {
                        EmptyState(
                            title = "还没有快照",
                            subtitle = "在机器详情页保存快照",
                        )
                    }

                    tab == 0 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 12.dp,
                                end = 16.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.machines, key = { it.id }) { machine ->
                                MachineCard(
                                    machine = machine,
                                    busy = busy,
                                    onOpen = { onOpenMachine(machine) },
                                    onAction = onAction,
                                    onDelete = { pendingMachineDelete = machine },
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 12.dp,
                                end = 16.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.snapshots, key = { it.id }) { snapshot ->
                                SnapshotCard(
                                    snapshot = snapshot,
                                    busy = busy,
                                    onCreate = {
                                        createFromSnapshot = snapshot
                                        showCreate = true
                                    },
                                    onDelete = { pendingSnapshotDelete = snapshot },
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
            state = state,
            snapshot = createFromSnapshot,
            busy = busy,
            onDismiss = {
                showCreate = false
                createFromSnapshot = null
            },
            onCreate = { request ->
                showCreate = false
                createFromSnapshot = null
                onCreate(request)
            },
        )
    }

    pendingMachineDelete?.let { machine ->
        ConfirmDialog(
            title = "删除 ${machine.name}？",
            text = "机器及其文件将被永久删除，快照会保留。",
            confirm = "删除",
            onConfirm = {
                pendingMachineDelete = null
                onDeleteMachine(machine)
            },
            onDismiss = { pendingMachineDelete = null },
        )
    }

    pendingSnapshotDelete?.let { snapshot ->
        ConfirmDialog(
            title = "删除快照 ${snapshot.name}？",
            text = "使用该快照创建的机器不受影响。",
            confirm = "删除",
            onConfirm = {
                pendingSnapshotDelete = null
                onDeleteSnapshot(snapshot)
            },
            onDismiss = { pendingSnapshotDelete = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MachineDetailScreen(
    state: UiState,
    machine: Machine,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (Machine, String) -> Unit,
    onDelete: (Machine) -> Unit,
    onRun: (String, String) -> Unit,
    onPublishPort: (Int, String, Boolean) -> Unit,
    onUnpublishPort: (Int) -> Unit,
    onDesktop: (String) -> Unit,
    onDesktopLink: () -> Unit,
    onSshToken: () -> Unit,
    onSaveSnapshot: (String, Boolean) -> Unit,
    onRestore: (Snapshot) -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
) {
    var showPublish by remember { mutableStateOf(false) }
    var showSaveSnapshot by remember { mutableStateOf(false) }
    var showRestore by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf(false) }
    val busy = state.refreshing || state.operation != null || state.detailBusy != null

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("返回") }
                },
                title = {
                    Column {
                        Text(machine.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = machine.id,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onRefresh,
                        enabled = !busy,
                    ) {
                        Text(if (state.refreshing) "刷新中…" else "刷新")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            StatusBanners(
                state = state,
                onDismissError = onDismissError,
                onDismissNotice = onDismissNotice,
            )

            if (state.detailLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "overview") { OverviewCard(machine) }
                item(key = "lifecycle") {
                    LifecycleCard(
                        machine = machine,
                        busy = busy,
                        onAction = onAction,
                        onDelete = { pendingDelete = true },
                    )
                }
                item(key = "command") {
                    CommandCard(
                        machine = machine,
                        exec = state.exec,
                        busy = busy,
                        onRun = onRun,
                    )
                }
                item(key = "desktop") {
                    DesktopCard(
                        machine = machine,
                        desktop = state.desktop,
                        linkUrl = state.desktopLink?.url,
                        linkExpiresAt = state.desktopLink?.expiresAt,
                        busy = busy,
                        onAction = onDesktop,
                        onLink = onDesktopLink,
                    )
                }
                item(key = "ports") {
                    PortsCard(
                        ports = state.ports,
                        enabled = state.portsEnabled,
                        lastPort = state.lastPort,
                        busy = busy,
                        onPublish = { showPublish = true },
                        onUnpublish = onUnpublishPort,
                    )
                }
                item(key = "ssh") {
                    SshCard(
                        machine = machine,
                        token = state.sshToken,
                        busy = busy,
                        onIssue = onSshToken,
                    )
                }
                item(key = "snapshots") {
                    SnapshotActionsCard(
                        machine = machine,
                        snapshots = state.snapshots,
                        busy = busy,
                        onSave = { showSaveSnapshot = true },
                        onRestore = { showRestore = true },
                    )
                }
            }
        }
    }

    if (showPublish) {
        PublishPortDialog(
            busy = busy,
            onDismiss = { showPublish = false },
            onPublish = { port, name, isPrivate ->
                showPublish = false
                onPublishPort(port, name, isPrivate)
            },
        )
    }

    if (showSaveSnapshot) {
        SaveSnapshotDialog(
            busy = busy,
            defaultName = "${machine.name}-snap",
            onDismiss = { showSaveSnapshot = false },
            onSave = { name, rootOnly ->
                showSaveSnapshot = false
                onSaveSnapshot(name, rootOnly)
            },
        )
    }

    if (showRestore) {
        RestoreSnapshotDialog(
            snapshots = state.snapshots,
            onDismiss = { showRestore = false },
            onRestore = { snapshot ->
                showRestore = false
                onRestore(snapshot)
            },
        )
    }

    if (pendingDelete) {
        ConfirmDialog(
            title = "删除 ${machine.name}？",
            text = "机器及其文件将被永久删除，快照会保留。",
            confirm = "删除",
            onConfirm = {
                pendingDelete = false
                onDelete(machine)
            },
            onDismiss = { pendingDelete = false },
        )
    }
}

@Composable
private fun StatusBanners(
    state: UiState,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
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
        MessageBanner(
            message = message,
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            onDismiss = onDismissError,
        )
    }

    state.notice?.let { message ->
        MessageBanner(
            message = message,
            container = MaterialTheme.colorScheme.secondaryContainer,
            content = MaterialTheme.colorScheme.onSecondaryContainer,
            onDismiss = onDismissNotice,
        )
    }
}

@Composable
private fun MessageBanner(
    message: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = content,
            )
            TextButton(onClick = onDismiss) {
                Text("关闭", color = content)
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MachineCard(
    machine: Machine,
    busy: Boolean,
    onOpen: () -> Unit,
    onAction: (Machine, String) -> Unit,
    onDelete: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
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
                machine.template?.let { template ->
                    Text(
                        text = "模板 ${template.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                machine.spec?.let { spec ->
                    Text(
                        text = specLabel(spec),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                machine.storage?.let { storage ->
                    Text(
                        text = "存储 ${storage.sizeGiB} GiB · ${storage.mountPath}",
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "查看详情 ›",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                machineQuickActions(
                    machine = machine,
                    busy = busy,
                    onAction = onAction,
                    onDelete = onDelete,
                )
            }
        }
    }
}

@Composable
private fun machineQuickActions(
    machine: Machine,
    busy: Boolean,
    onAction: (Machine, String) -> Unit,
    onDelete: () -> Unit,
) {
    when (machine.state) {
        "running" -> {
            TextButton(
                onClick = { onAction(machine, "suspend") },
                enabled = !busy,
            ) {
                Text("暂停")
            }
            TextButton(
                onClick = { onAction(machine, "stop") },
                enabled = !busy,
            ) {
                Text("停止")
            }
        }

        "suspended" -> {
            TextButton(
                onClick = { onAction(machine, "resume") },
                enabled = !busy,
            ) {
                Text("恢复")
            }
            TextButton(onClick = onDelete, enabled = !busy) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }

        "stopped", "error" -> {
            TextButton(
                onClick = { onAction(machine, "start") },
                enabled = !busy,
            ) {
                Text("启动")
            }
            TextButton(onClick = onDelete, enabled = !busy) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }

        else -> {
            TextButton(
                onClick = onDelete,
                enabled = !busy && !machine.isTransitional,
            ) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SnapshotCard(
    snapshot: Snapshot,
    busy: Boolean,
    onCreate: () -> Unit,
    onDelete: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = snapshot.id,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SnapshotBadge(snapshot.status)
            }

            snapshot.description?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall)
            }

            Text(
                text = buildString {
                    append("来源 ${snapshot.sourceMachineId}")
                    snapshot.dataSizeBytes?.let { append(" · 数据 ${bytesToGiB(it)} GiB") }
                    snapshot.rootSizeBytes?.let { append(" · 系统 ${bytesToGiB(it)} GiB") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            snapshot.createdAt?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            snapshot.error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (snapshot.status == "pending") {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCreate,
                    enabled = !busy && snapshot.status == "ready",
                ) {
                    Text("用此快照新建")
                }
                OutlinedButton(onClick = onDelete, enabled = !busy) {
                    Text("删除")
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(machine: Machine) {
    SectionCard(title = "概览") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = machine.desiredState.ifBlank { machine.state },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StateBadge(machine.state, machine.runtime?.ready == true)
        }
        HorizontalDivider()
        LabeledValue("模板", machine.template?.let { "${it.id} @ ${it.version}" } ?: "—")
        LabeledValue("规格", machine.spec?.let { specLabel(it) } ?: "—")
        LabeledValue(
            "存储",
            machine.storage?.let {
                "${it.sizeGiB} GiB · ${it.mountPath}${if (it.synced) "" else " · 同步中"}"
            } ?: "—",
        )
        LabeledValue("登录用户", machine.guestUser ?: "—")
        LabeledValue(
            "空闲暂停",
            machine.autoSuspendAfterSeconds?.let {
                if (it == 0) "关闭" else "${it / 60} 分钟"
            } ?: "—",
        )
        LabeledValue(
            "最长运行",
            machine.maxRunMinutes?.let { if (it < 0) "不限制" else "$it 分钟" } ?: "—",
        )
        machine.readyAt?.let { LabeledValue("就绪时间", it) }
        machine.lastError?.let {
            Text(
                text = "${it.code}: ${it.message}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun LifecycleCard(
    machine: Machine,
    busy: Boolean,
    onAction: (Machine, String) -> Unit,
    onDelete: () -> Unit,
) {
    SectionCard(title = "生命周期") {
        if (machine.isTransitional) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Button(
                        onClick = { onAction(machine, "start") },
                        enabled = !busy,
                    ) {
                        Text("重新启动")
                    }
                }

                "stopped", "error" -> {
                    Button(
                        onClick = { onAction(machine, "start") },
                        enabled = !busy,
                    ) {
                        Text("启动")
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onDelete,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("删除机器", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun CommandCard(
    machine: Machine,
    exec: ExecOutput?,
    busy: Boolean,
    onRun: (String, String) -> Unit,
) {
    var command by rememberSaveable(machine.id) { mutableStateOf("") }
    var cwd by rememberSaveable(machine.id) { mutableStateOf("") }
    val running = machine.state == "running"

    SectionCard(title = "运行命令") {
        Text(
            text = if (running) {
                "以登录用户执行 bash -lc，非零退出码仍算成功响应。"
            } else {
                "机器未运行，启动后才能执行命令。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = command,
            onValueChange = { command = it },
            label = { Text("命令") },
            placeholder = { Text("uname -a && df -h") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = cwd,
            onValueChange = { cwd = it },
            label = { Text("工作目录（可选）") },
            placeholder = { Text("/data/home") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onRun(command, cwd) },
            enabled = running && command.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (exec?.running == true) "执行中…" else "运行")
        }

        exec?.let { result ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "$ ${result.command}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = when {
                            result.running -> "运行中…"
                            result.error != null -> result.error
                            result.timedOut -> "超时 · exit ${result.exitCode}"
                            else -> "exit ${result.exitCode}" +
                                if (result.truncated) " · 输出已截断" else ""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (result.error != null || (result.exitCode ?: 0) != 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (result.running) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (result.stdout.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = result.stdout.trimEnd(),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                    if (result.stderr.isNotBlank()) {
                        Text(
                            text = "stderr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        SelectionContainer {
                            Text(
                                text = result.stderr.trimEnd(),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopCard(
    machine: Machine,
    desktop: Desktop?,
    linkUrl: String?,
    linkExpiresAt: String?,
    busy: Boolean,
    onAction: (String) -> Unit,
    onLink: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val running = machine.state == "running"

    SectionCard(title = "桌面") {
        if (!running) {
            Text(
                text = "机器未运行，启动后可使用桌面。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val status = when {
                desktop == null -> "状态未知"
                desktop.installing -> "安装中"
                desktop.failed -> "安装失败"
                desktop.running -> "运行中"
                desktop.installed -> "已安装，未启动"
                else -> "未安装"
            }
            LabeledValue("状态", status)
            desktop?.controller?.let {
                LabeledValue("控制权", if (it == "human") "人工" else "Agent")
            }
            desktop?.hint?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            desktop?.controlError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            desktop?.log?.takeIf { it.isNotBlank() }?.let {
                SelectionContainer {
                    Text(
                        text = it.takeLast(1200),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onAction("status") }, enabled = running && !busy) {
                Text("状态")
            }
            OutlinedButton(
                onClick = { onAction("install") },
                enabled = running &&
                    !busy &&
                    desktop?.installed != true &&
                    desktop?.installing != true,
            ) {
                Text("安装")
            }
            Button(
                onClick = { onAction("start") },
                enabled = running &&
                    !busy &&
                    desktop?.installed == true &&
                    desktop?.running != true &&
                    desktop?.installing != true,
            ) {
                Text("启动")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onAction("takeover") },
                enabled = running && !busy && desktop?.running == true,
            ) {
                Text("接管")
            }
            OutlinedButton(
                onClick = { onAction("handback") },
                enabled = running && !busy && desktop?.running == true,
            ) {
                Text("交还")
            }
            OutlinedButton(
                onClick = onLink,
                enabled = running && !busy,
            ) {
                Text("观看链接")
            }
        }

        linkUrl?.let { url ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "桌面链接（任何人可打开）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SelectionContainer {
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    linkExpiresAt?.let {
                        Text(
                            text = "过期时间 $it",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { uriHandler.openUri(url) }) {
                            Text("打开")
                        }
                        CopyButton(text = url)
                    }
                }
            }
        }
    }
}

@Composable
private fun PortsCard(
    ports: List<PublicPort>,
    enabled: Boolean,
    lastPort: PublicPort?,
    busy: Boolean,
    onPublish: () -> Unit,
    onUnpublish: (Int) -> Unit,
) {
    val uriHandler = LocalUriHandler.current

    SectionCard(title = "公网端口") {
        Text(
            text = if (enabled) {
                "给机器里的 HTTP 服务分配 HTTPS 链接；发布不会启动服务。"
            } else {
                "服务端未启用公网端口。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        lastPort?.tokenUrl?.let { tokenUrl ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "私密端口 ${lastPort.port} 的 tokenUrl 只显示这一次",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    SelectionContainer {
                        Text(
                            text = tokenUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { uriHandler.openUri(tokenUrl) }) {
                            Text("打开")
                        }
                        CopyButton(text = tokenUrl)
                    }
                }
            }
        }

        if (ports.isEmpty()) {
            Text(
                text = "还没有发布的端口。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ports.forEach { port ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${port.port} · ${port.name.ifBlank { "未命名" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (port.access == "private") "私密" else "公开",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (port.url.isNotBlank()) {
                    SelectionContainer {
                        Text(
                            text = port.url,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (port.url.startsWith("https://")) {
                            TextButton(onClick = { uriHandler.openUri(port.url) }) {
                                Text("打开")
                            }
                        }
                        CopyButton(text = port.url)
                        TextButton(
                            onClick = { onUnpublish(port.port) },
                            enabled = !busy,
                        ) {
                            Text("取消发布", color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    Text(
                        text = "URL 未配置",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            }
        }

        Button(
            onClick = onPublish,
            enabled = enabled && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("发布端口")
        }
    }
}

@Composable
private fun SshCard(
    machine: Machine,
    token: sh.instabox.app.data.SSHToken?,
    busy: Boolean,
    onIssue: () -> Unit,
) {
    SectionCard(title = "SSH") {
        Text(
            text = "生成临时 SSH token，无需上传公钥；token 只显示一次。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onIssue,
            enabled = machine.state != "deleting" && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("生成 SSH 登录命令")
        }

        token?.let {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = it.command,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    it.expiresAt?.let { expires ->
                        Text(
                            text = "过期时间 $expires",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    it.hostKeyFingerprint?.let { fingerprint ->
                        Text(
                            text = "Host key $fingerprint",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CopyButton(text = it.command)
                        it.moshCommand?.let { mosh ->
                            CopyButton(text = mosh, label = "复制 mosh")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotActionsCard(
    machine: Machine,
    snapshots: List<Snapshot>,
    busy: Boolean,
    onSave: () -> Unit,
    onRestore: () -> Unit,
) {
    val own = snapshots.filter { it.sourceMachineId == machine.id }
    val ready = snapshots.count { it.status == "ready" }

    SectionCard(title = "快照") {
        Text(
            text = "快照保存系统盘与 /data，不包含内存和运行中的程序。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSave, enabled = !busy) {
                Text("保存快照")
            }
            OutlinedButton(
                onClick = onRestore,
                enabled = !busy && ready > 0,
            ) {
                Text("恢复快照…")
            }
        }
        Text(
            text = "本机快照 ${own.size} 个 · 可用快照 $ready 个",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        own.take(5).forEach { snapshot ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = snapshot.name,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = snapshot.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun CopyButton(text: String, label: String = "复制") {
    val clipboard = LocalClipboardManager.current
    var copied by remember(text) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }

    TextButton(
        onClick = {
            clipboard.setText(AnnotatedString(text))
            copied = true
        },
    ) {
        Text(if (copied) "已复制" else label)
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
    Badge(label = label, color = color)
}

@Composable
private fun SnapshotBadge(status: String) {
    val color = when (status) {
        "ready" -> MaterialTheme.colorScheme.secondary
        "failed" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Badge(label = status, color = color)
}

@Composable
private fun Badge(label: String, color: androidx.compose.ui.graphics.Color) {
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
private fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun CreateMachineDialog(
    state: UiState,
    snapshot: Snapshot?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (CreateRequest) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var selectedTemplate by rememberSaveable { mutableStateOf("") }

    val templateIds = remember(state.templates) { creatableTemplateIds(state.templates) }
    val template = selectedTemplate.takeIf { it in templateIds }
        ?: templateIds.firstOrNull().orEmpty()
    val specs = state.me?.allowedSpecs?.takeIf { it.isNotEmpty() } ?: DEFAULT_SPECS
    var selectedSpecVcpus by rememberSaveable { mutableStateOf(0) }
    var selectedSpecMem by rememberSaveable { mutableStateOf(0) }
    val spec = specs.firstOrNull {
        it.vcpus == selectedSpecVcpus && it.memMiB == selectedSpecMem
    } ?: specs.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (snapshot == null) "新建机器" else "从快照新建") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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

                if (snapshot != null) {
                    Text(
                        text = "来源快照：${snapshot.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("模板", style = MaterialTheme.typography.labelLarge)
                    templateIds.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { id ->
                                FilterChip(
                                    selected = template == id,
                                    onClick = { selectedTemplate = id },
                                    label = { Text(id) },
                                )
                            }
                        }
                    }
                }

                if (specs.size > 1) {
                    Text("规格", style = MaterialTheme.typography.labelLarge)
                    specs.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { option ->
                                FilterChip(
                                    selected = option.vcpus == spec.vcpus &&
                                        option.memMiB == spec.memMiB,
                                    onClick = {
                                        selectedSpecVcpus = option.vcpus
                                        selectedSpecMem = option.memMiB
                                    },
                                    label = { Text(specLabel(option)) },
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = specLabel(spec),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = "创建后自动启动。免费计划可用 agent-browser、android、omarchy、ci。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onCreate(
                        CreateRequest(
                            name = name.trim(),
                            templateId = if (snapshot == null) template else null,
                            vcpus = spec.vcpus,
                            memMiB = spec.memMiB,
                            snapshotId = snapshot?.id,
                        ),
                    )
                },
                enabled = !busy && (snapshot != null || template.isNotEmpty()),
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
private fun PublishPortDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (Int, String, Boolean) -> Unit,
) {
    var port by rememberSaveable { mutableStateOf("3000") }
    var name by rememberSaveable { mutableStateOf("") }
    var isPrivate by rememberSaveable { mutableStateOf(false) }
    val value = port.toIntOrNull()
    val valid = value != null && value in 1024..65535

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发布端口") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit).take(5) },
                    label = { Text("端口") },
                    placeholder = { Text("3000") },
                    singleLine = true,
                    isError = port.isNotEmpty() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("名称（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    Column {
                        Text("私密访问", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "需要 tokenUrl 或 Bearer token 才能访问。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "端口范围 1024-65535。私密 token 只返回一次。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (value != null) onPublish(value, name.trim(), isPrivate) },
                enabled = valid && !busy,
            ) {
                Text("发布")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun SaveSnapshotDialog(
    busy: Boolean,
    defaultName: String,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(defaultName.take(63)) }
    var rootOnly by rememberSaveable { mutableStateOf(false) }
    val valid = name.length in 1..63 &&
        name.first().isLetterOrDigit() &&
        name.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("保存快照") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { value ->
                        name = value.filter {
                            it in 'a'..'z' || it in '0'..'9' || it == '-'
                        }.trimStart('-').take(63)
                    },
                    label = { Text("快照名称") },
                    singleLine = true,
                    isError = name.isNotEmpty() && !valid,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Switch(checked = rootOnly, onCheckedChange = { rootOnly = it })
                    Column {
                        Text("仅系统盘", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "不保存 /data 中的数据。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "运行中的机器的快照会异步上传，状态从 pending 变为 ready。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, rootOnly) },
                enabled = valid && !busy,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun RestoreSnapshotDialog(
    snapshots: List<Snapshot>,
    onDismiss: () -> Unit,
    onRestore: (Snapshot) -> Unit,
) {
    val ready = snapshots.filter { it.status == "ready" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("恢复快照") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "恢复会覆盖系统盘和 /data，当前数据将丢失。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                if (ready.isEmpty()) {
                    Text(
                        text = "没有可用的快照。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ready.forEach { snapshot ->
                    TextButton(
                        onClick = { onRestore(snapshot) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(snapshot.name)
                            Text(
                                text = "${snapshot.sourceMachineId} · ${snapshot.createdAt.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

private fun creatableTemplateIds(templates: List<sh.instabox.app.data.Template>): List<String> {
    val ids = templates
        .filter {
            it.hidden != true &&
                it.creatable != false &&
                it.restricted != true &&
                it.gpu != true &&
                it.os == null
        }
        .sortedWith(compareByDescending<sh.instabox.app.data.Template> { it.latest == true })
        .map { it.id }
        .distinct()
    return ids.ifEmpty { DEFAULT_TEMPLATE_IDS }
}

private fun specLabel(spec: MachineSpec): String {
    val memory = if (spec.memMiB >= 1024) {
        "${spec.memMiB / 1024} GiB"
    } else {
        "${spec.memMiB} MiB"
    }
    return "${spec.vcpus} vCPU / $memory"
}

private fun bytesToGiB(bytes: Long): String =
    String.format("%.1f", bytes / 1024.0 / 1024.0 / 1024.0)

private val DEFAULT_TEMPLATE_IDS = listOf("agent-browser", "android", "omarchy", "ci")
private val DEFAULT_SPECS = listOf(MachineSpec(vcpus = 4, memMiB = 8192))
