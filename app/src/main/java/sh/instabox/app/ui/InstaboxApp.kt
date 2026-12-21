@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package sh.instabox.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Box(modifier = Modifier.fillMaxSize()) {
        AppBackdrop()
        stateHolder.SaveableStateProvider("main") {
            InstaboxContent(
                state = state,
                viewModel = viewModel,
                onOpenAgentsAnywhere = { showAgentsAnywhere = true },
            )
        }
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
    val c = LocalAppColors.current
    val uriHandler = LocalUriHandler.current
    var apiKey by rememberSaveable { mutableStateOf("") }
    var showKey by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 34.dp, bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppBrandMark(size = 82.dp, icon = Icons.Rounded.CloudQueue)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "InstaBox",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                letterSpacing = (-0.6).sp,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "每台云机器，一个独立的 Linux",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
            )
            Spacer(Modifier.height(28.dp))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                padding = PaddingValues(20.dp),
            ) {
                state.error?.let { message ->
                    AppErrorBanner(message = message, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                }
                AppTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "API Key",
                    placeholder = "ibk_…",
                    enabled = !state.loading,
                    leadingIcon = Icons.Rounded.Key,
                    trailingIcon = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { showKey = !showKey },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "隐藏 API Key" else "显示 API Key",
                                tint = c.textTertiary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    },
                    visualTransformation = if (showKey) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                )
                Spacer(Modifier.height(14.dp))
                AppGradientButton(
                    text = if (state.loading) "正在连接…" else "连接 InstaBox",
                    icon = Icons.Rounded.ArrowForward,
                    loading = state.loading,
                    enabled = !state.loading && apiKey.isNotBlank(),
                    onClick = { onConnect(apiKey) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(14.dp))
                AppSoftButton(
                    text = "获取 API Key",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = {
                        runCatching {
                            uriHandler.openUri("https://dashboard.instabox.sh/dashboard/api-keys")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 46.dp,
                    containerColor = c.surfaceMuted,
                    contentColor = c.textSecondary,
                    borderColor = c.border,
                )
                Spacer(Modifier.height(9.dp))
                Text(
                    text = "建议授予 machines、images 读写权限",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(14.dp))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                padding = PaddingValues(14.dp),
                onClick = onOpenAgentsAnywhere,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppBrandMark(size = 46.dp, icon = Icons.Rounded.AutoAwesome, shadowElevation = 8.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Agents Anywhere",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "远程管理 AI Agent 会话 · 原生客户端",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = c.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "API Key 由 Android Keystore 加密保存在本机",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun InstaHomeTopBar(
    login: String,
    refreshing: Boolean,
    refreshEnabled: Boolean,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    logoutEnabled: Boolean,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppBrandMark(size = 42.dp, icon = Icons.Rounded.CloudQueue, shadowElevation = 8.dp)
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = "InstaBox",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(c.green),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (login.isNotBlank()) "@$login · 云 Linux 工作台" else "云 Linux 工作台",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AppIconActionButton(
            icon = Icons.Rounded.Refresh,
            contentDescription = "刷新",
            onClick = onRefresh,
            enabled = refreshEnabled,
            loading = refreshing,
        )
        Spacer(Modifier.width(8.dp))
        AppIconActionButton(
            icon = Icons.Rounded.Logout,
            contentDescription = "退出登录",
            onClick = onLogout,
            enabled = logoutEnabled,
            tint = c.textSecondary,
        )
    }
}

@Composable
private fun InstaStatusBanners(
    state: UiState,
    onRetry: (() -> Unit)?,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
) {
    val c = LocalAppColors.current
    if (state.operation == null && state.error == null && state.notice == null) return
    Column(modifier = Modifier.fillMaxWidth()) {
        state.operation?.let { operation ->
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(shape)
                    .background(c.accentSoft)
                    .border(1.dp, c.accent.copy(alpha = 0.22f), shape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = c.accent,
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = operation,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.accentText,
                )
            }
        }
        state.error?.let { message ->
            AppErrorBanner(
                message = message,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                onRetry = onRetry,
                onDismiss = onDismissError,
            )
        }
        AppNoticeBanner(state.notice, onDismissNotice)
    }
}

@Composable
private fun InstaBottomNav(
    selectedTab: Int,
    machineCount: Int,
    snapshotCount: Int,
    onSelectTab: (Int) -> Unit,
    onOpenAgentsAnywhere: () -> Unit,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.surfaceElevated.copy(alpha = if (c.dark) 0.92f else 1f))
                .border(1.dp, Brush.verticalGradient(listOf(c.borderStrong, c.border)), shape)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InstaNavItem(
                icon = Icons.Rounded.Dns,
                label = "机器",
                badge = machineCount,
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f),
            )
            InstaNavItem(
                icon = Icons.Rounded.PhotoCamera,
                label = "快照",
                badge = snapshotCount,
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1f),
            )
            InstaNavItem(
                icon = Icons.Rounded.AutoAwesome,
                label = "Agents Anywhere",
                badge = null,
                selected = false,
                accent = true,
                onClick = onOpenAgentsAnywhere,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun InstaNavItem(
    icon: ImageVector,
    label: String,
    badge: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val c = LocalAppColors.current
    val fg = when {
        selected || accent -> c.accentText
        else -> c.textSecondary
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) c.accentSoft else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            if (badge != null && badge > 0) {
                Text(
                    text = if (badge > 99) "99+" else "$badge",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected || accent) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class HeroMetric(
    val value: String,
    val label: String,
    val color: Color? = null,
)

@Composable
private fun InstaOverviewHero(
    icon: ImageVector,
    title: String,
    subtitle: String,
    stats: List<HeroMetric>,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(c.heroStart, c.heroEnd, c.accent.copy(alpha = if (c.dark) 0.16f else 0.10f)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        c.accent.copy(alpha = if (c.dark) 0.34f else 0.24f),
                        c.border,
                    ),
                ),
                shape = shape,
            )
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppBrandMark(size = 50.dp, icon = icon, shadowElevation = 10.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stats.forEach { metric ->
                    val cellShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(cellShape)
                            .background(c.surfaceElevated.copy(alpha = if (c.dark) 0.46f else 0.74f))
                            .border(1.dp, c.border, cellShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = metric.value,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = metric.color ?: c.textPrimary,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = metric.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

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
    val c = LocalAppColors.current
    var tab by rememberSaveable { mutableStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var createFromSnapshot by remember { mutableStateOf<Snapshot?>(null) }
    var pendingMachineDelete by remember { mutableStateOf<Machine?>(null) }
    var pendingSnapshotDelete by remember { mutableStateOf<Snapshot?>(null) }
    val mutationBusy = state.operation != null || state.detailBusy != null
    val busy = state.refreshing || mutationBusy

    val machines = state.machines
    val snapshots = state.snapshots
    val runningCount = machines.count { it.state == "running" }
    val suspendedCount = machines.count { it.state == "suspended" }
    val readySnapshots = snapshots.count { it.status == "ready" }
    val pendingSnapshots = snapshots.count { it.status == "pending" }
    val me = state.me
    val login = me?.login.orEmpty()
    val workspaceSubtitle = listOfNotNull(
        me?.name?.takeIf { it.isNotBlank() },
        login.takeIf { it.isNotBlank() }?.let { "@$it" },
        me?.orgId?.takeIf { it.isNotBlank() }?.let { "Org $it" },
    ).distinct().joinToString(" · ").ifBlank { "每台云机器，一个独立的 Linux" }

    Column(modifier = Modifier.fillMaxSize()) {
        InstaHomeTopBar(
            login = login,
            refreshing = state.refreshing,
            refreshEnabled = !busy,
            onRefresh = onRefresh,
            onLogout = onLogout,
            logoutEnabled = !mutationBusy,
        )
        InstaStatusBanners(
            state = state,
            onRetry = onRefresh,
            onDismissError = onDismissError,
            onDismissNotice = onDismissNotice,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                (state.loading || state.refreshing) && machines.isEmpty() && snapshots.isEmpty() -> {
                    AppLoadingState(
                        text = "正在同步工作区…",
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                tab == 0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "hero") {
                            InstaOverviewHero(
                                icon = Icons.Rounded.CloudQueue,
                                title = "云 Linux 工作区",
                                subtitle = workspaceSubtitle,
                                stats = listOf(
                                    HeroMetric("$runningCount", "运行中", c.greenText),
                                    HeroMetric("$suspendedCount", "已暂停", c.amberText),
                                    HeroMetric("${machines.size}", "全部机器"),
                                ),
                            )
                        }
                        item(key = "section") {
                            AppSectionHeader(
                                title = "我的机器",
                                trailing = "共 ${machines.size} 台",
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        if (machines.isEmpty()) {
                            item(key = "empty") {
                                AppEmptyState(
                                    icon = Icons.Rounded.Dns,
                                    title = "还没有机器",
                                    message = "点击右下角「新建机器」，创建第一台云 Linux。",
                                    actionText = "新建机器",
                                    actionIcon = Icons.Rounded.Add,
                                    onAction = {
                                        createFromSnapshot = null
                                        showCreate = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            items(machines, key = { it.id }) { machine ->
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
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "hero") {
                            InstaOverviewHero(
                                icon = Icons.Rounded.PhotoCamera,
                                title = "快照库",
                                subtitle = "保存系统盘与 /data 的磁盘镜像",
                                stats = listOf(
                                    HeroMetric("${snapshots.size}", "全部快照"),
                                    HeroMetric("$readySnapshots", "可用", c.greenText),
                                    HeroMetric(
                                        value = "$pendingSnapshots",
                                        label = "生成中",
                                        color = if (pendingSnapshots > 0) c.amberText else null,
                                    ),
                                ),
                            )
                        }
                        item(key = "section") {
                            AppSectionHeader(
                                title = "快照",
                                trailing = "共 ${snapshots.size} 个",
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        if (snapshots.isEmpty()) {
                            item(key = "empty") {
                                AppEmptyState(
                                    icon = Icons.Rounded.PhotoCamera,
                                    title = "还没有快照",
                                    message = "进入机器详情页，即可保存系统盘与 /data 快照。",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            items(snapshots, key = { it.id }) { snapshot ->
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

            AppGradientButton(
                text = "新建机器",
                icon = Icons.Rounded.Add,
                onClick = {
                    createFromSnapshot = null
                    showCreate = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp),
                height = 48.dp,
            )
        }

        InstaBottomNav(
            selectedTab = tab,
            machineCount = machines.size,
            snapshotCount = snapshots.size,
            onSelectTab = { tab = it },
            onOpenAgentsAnywhere = onOpenAgentsAnywhere,
        )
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

@Composable
private fun MachineStatePill(machine: Machine) {
    val c = LocalAppColors.current
    val ready = machine.runtime?.ready == true
    val (label, fg, bg) = when (machine.state) {
        "running" -> if (ready) {
            Triple("运行中", c.greenText, c.greenSoft)
        } else {
            Triple("启动中", c.accentText, c.accentSoft)
        }
        "suspended" -> Triple("已暂停", c.amberText, c.amberSoft)
        "stopped" -> Triple("已停止", c.textSecondary, c.surfaceMuted)
        "error" -> Triple("错误", c.redText, c.redSoft)
        "creating" -> Triple("创建中", c.accentText, c.accentSoft)
        "starting" -> Triple("启动中", c.accentText, c.accentSoft)
        "stopping" -> Triple("停止中", c.accentText, c.accentSoft)
        "suspending" -> Triple("暂停中", c.accentText, c.accentSoft)
        "resuming" -> Triple("恢复中", c.accentText, c.accentSoft)
        "deleting" -> Triple("删除中", c.redText, c.redSoft)
        else -> Triple(machine.state.ifBlank { "未知" }, c.textSecondary, c.surfaceMuted)
    }
    AppPill(text = label, container = bg, contentColor = fg, dotColor = fg)
}

@Composable
private fun SnapshotStatusPill(status: String) {
    val c = LocalAppColors.current
    when (status) {
        "ready" -> AppPill("可用", c.greenSoft, c.greenText, dotColor = c.green)
        "pending" -> AppPill("生成中", c.amberSoft, c.amberText, dotColor = c.amber)
        "failed" -> AppPill("失败", c.redSoft, c.redText, dotColor = c.red)
        else -> AppPill(status.ifBlank { "未知" }, c.surfaceMuted, c.textSecondary)
    }
}

private fun machineIcon(templateId: String?): ImageVector {
    val id = templateId.orEmpty().lowercase()
    return if (id.contains("android") || id.contains("ios")) {
        Icons.Rounded.Smartphone
    } else {
        Icons.Rounded.Computer
    }
}

private fun desiredStateLabel(raw: String): String = when (raw) {
    "running" -> "运行"
    "stopped" -> "停止"
    "suspended" -> "暂停"
    else -> raw
}

@Composable
private fun MachineCard(
    machine: Machine,
    busy: Boolean,
    onOpen: () -> Unit,
    onAction: (Machine, String) -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current
    val running = machine.state == "running"
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(15.dp),
        onClick = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconTile(
                icon = machineIcon(machine.template?.id),
                tint = if (running) c.accent else c.textSecondary,
                container = if (running) c.accentSoft else c.surfaceMuted,
                size = 48.dp,
                corner = 16.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = machine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    MachineStatePill(machine)
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = machine.id,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = c.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(11.dp))
        val meta = buildList {
            machine.template?.let {
                add(Icons.Rounded.Category to "模板 ${it.id}")
            }
            machine.spec?.let {
                add(Icons.Rounded.Memory to specLabel(it))
            }
            machine.storage?.let {
                add(Icons.Rounded.Storage to "${it.sizeGiB} GiB · ${it.mountPath}")
            }
        }
        if (meta.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                meta.forEach { (icon, text) ->
                    AppPill(
                        text = text,
                        container = c.surfaceMuted,
                        contentColor = c.textSecondary,
                        icon = icon,
                    )
                }
            }
        }
        machine.lastError?.let { error ->
            Spacer(Modifier.height(10.dp))
            AppErrorBanner(
                message = "${error.code}: ${error.message}",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (machine.isTransitional) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = c.accent,
                trackColor = c.surfaceMuted,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "查看详情",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.accentText,
                modifier = Modifier.weight(1f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MachineQuickActions(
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
private fun MachineQuickActions(
    machine: Machine,
    busy: Boolean,
    onAction: (Machine, String) -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current
    when (machine.state) {
        "running" -> {
            AppSoftButton(
                text = "暂停",
                icon = Icons.Rounded.Pause,
                onClick = { onAction(machine, "suspend") },
                enabled = !busy,
                height = 38.dp,
                containerColor = c.amberSoft,
                contentColor = c.amberText,
                borderColor = c.amber.copy(alpha = 0.25f),
            )
            AppSoftButton(
                text = "停止",
                icon = Icons.Rounded.Stop,
                onClick = { onAction(machine, "stop") },
                enabled = !busy,
                height = 38.dp,
                containerColor = c.surfaceMuted,
                contentColor = c.textSecondary,
                borderColor = c.border,
            )
        }
        "suspended" -> {
            AppSoftButton(
                text = "恢复",
                icon = Icons.Rounded.PlayArrow,
                onClick = { onAction(machine, "resume") },
                enabled = !busy,
                height = 38.dp,
            )
            AppSoftButton(
                text = "删除",
                icon = Icons.Rounded.Delete,
                onClick = onDelete,
                enabled = !busy,
                height = 38.dp,
                containerColor = c.redSoft,
                contentColor = c.redText,
                borderColor = c.red.copy(alpha = 0.24f),
            )
        }
        "stopped", "error" -> {
            AppSoftButton(
                text = "启动",
                icon = Icons.Rounded.PlayArrow,
                onClick = { onAction(machine, "start") },
                enabled = !busy,
                height = 38.dp,
            )
            AppSoftButton(
                text = "删除",
                icon = Icons.Rounded.Delete,
                onClick = onDelete,
                enabled = !busy,
                height = 38.dp,
                containerColor = c.redSoft,
                contentColor = c.redText,
                borderColor = c.red.copy(alpha = 0.24f),
            )
        }
        else -> {
            AppSoftButton(
                text = "删除",
                icon = Icons.Rounded.Delete,
                onClick = onDelete,
                enabled = !busy && !machine.isTransitional,
                height = 38.dp,
                containerColor = c.redSoft,
                contentColor = c.redText,
                borderColor = c.red.copy(alpha = 0.24f),
            )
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
    val c = LocalAppColors.current
    val ready = snapshot.status == "ready"
    val failed = snapshot.status == "failed"
    val pending = snapshot.status == "pending"
    val tint = when {
        failed -> c.red
        pending -> c.amber
        else -> c.accent
    }
    val container = when {
        failed -> c.redSoft
        pending -> c.amberSoft
        else -> c.accentSoft
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(15.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            AppIconTile(
                icon = Icons.Rounded.PhotoCamera,
                tint = tint,
                container = container,
                size = 48.dp,
                corner = 16.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = snapshot.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    SnapshotStatusPill(snapshot.status)
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = snapshot.id,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = c.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                snapshot.description?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Computer,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "来源 ${snapshot.sourceMachineId}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        val metrics = buildList {
            snapshot.dataSizeBytes?.let { add("数据 ${bytesToGiB(it)} GiB") }
            snapshot.rootSizeBytes?.let { add("系统 ${bytesToGiB(it)} GiB") }
            snapshot.createdAt?.let { add(appFormatTime(it)) }
        }
        if (metrics.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                metrics.forEach { text ->
                    AppPill(
                        text = text,
                        container = c.surfaceMuted,
                        contentColor = c.textSecondary,
                    )
                }
            }
        }
        snapshot.error?.let {
            Spacer(Modifier.height(10.dp))
            AppErrorBanner(message = it, modifier = Modifier.fillMaxWidth())
        }
        if (pending) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = c.amber,
                trackColor = c.surfaceMuted,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppSoftButton(
                text = "用此快照新建",
                icon = Icons.Rounded.Add,
                onClick = onCreate,
                enabled = !busy && ready,
                modifier = Modifier.weight(1f),
                height = 42.dp,
                containerColor = c.accentSoft,
                contentColor = c.accentText,
                borderColor = c.accent.copy(alpha = 0.26f),
            )
            AppSoftButton(
                text = "删除",
                icon = Icons.Rounded.Delete,
                onClick = onDelete,
                enabled = !busy,
                height = 42.dp,
                containerColor = c.redSoft,
                contentColor = c.redText,
                borderColor = c.red.copy(alpha = 0.24f),
            )
        }
    }
}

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
    val c = LocalAppColors.current
    var showPublish by remember { mutableStateOf(false) }
    var showSaveSnapshot by remember { mutableStateOf(false) }
    var showRestore by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf(false) }
    val busy = state.refreshing || state.operation != null || state.detailBusy != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AppTopBar(
            title = machine.name,
            subtitle = "云机器 · ${machine.id}",
            onBack = onBack,
            actions = {
                AppIconActionButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "刷新",
                    onClick = onRefresh,
                    enabled = !busy,
                    loading = state.refreshing,
                )
            },
        )
        InstaStatusBanners(
            state = state,
            onRetry = onRefresh,
            onDismissError = onDismissError,
            onDismissNotice = onDismissNotice,
        )
        if (state.detailLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = c.accent,
                trackColor = Color.Transparent,
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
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
private fun InstaSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAppColors.current
    AppCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconTile(
                icon = icon,
                tint = c.accent,
                container = c.accentSoft,
                size = 36.dp,
                corner = 12.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun InfoCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.surfaceMuted)
            .border(1.dp, c.border, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textTertiary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = c.textPrimary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OverviewCard(machine: Machine) {
    val c = LocalAppColors.current
    val cells = buildList {
        add("模板" to (machine.template?.let { "${it.id} @ ${it.version}" } ?: "—"))
        add("规格" to (machine.spec?.let { specLabel(it) } ?: "—"))
        add(
            "存储" to (
                machine.storage?.let {
                    "${it.sizeGiB} GiB · ${it.mountPath}${if (it.synced) "" else " · 同步中"}"
                } ?: "—"
                ),
        )
        add("登录用户" to (machine.guestUser ?: "—"))
        add(
            "空闲暂停" to (
                machine.autoSuspendAfterSeconds?.let {
                    if (it == 0) "关闭" else "${it / 60} 分钟"
                } ?: "—"
                ),
        )
        add(
            "最长运行" to (
                machine.maxRunMinutes?.let { if (it < 0) "不限制" else "$it 分钟" } ?: "—"
                ),
        )
        machine.readyAt?.let { add("就绪时间" to appFormatTime(it)) }
    }
    InstaSectionCard(
        title = "概览",
        icon = Icons.Rounded.Info,
        subtitle = "状态与资源配置",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MachineStatePill(machine)
            if (machine.desiredState.isNotBlank() && machine.desiredState != machine.state) {
                Spacer(Modifier.width(8.dp))
                AppPill(
                    text = "目标 · ${desiredStateLabel(machine.desiredState)}",
                    container = c.surfaceMuted,
                    contentColor = c.textSecondary,
                )
            }
        }
        cells.chunked(2).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (label, value) ->
                    InfoCell(
                        label = label,
                        value = value,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        machine.lastError?.let {
            AppErrorBanner(
                message = "${it.code}: ${it.message}",
                modifier = Modifier.fillMaxWidth(),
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
    val c = LocalAppColors.current
    InstaSectionCard(
        title = "生命周期",
        icon = Icons.Rounded.PowerSettingsNew,
        subtitle = "启动、暂停、停止或删除机器",
    ) {
        if (machine.isTransitional) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = c.accent,
                trackColor = c.surfaceMuted,
            )
        }
        when (machine.state) {
            "running" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSoftButton(
                        text = "暂停",
                        icon = Icons.Rounded.Pause,
                        onClick = { onAction(machine, "suspend") },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        containerColor = c.amberSoft,
                        contentColor = c.amberText,
                        borderColor = c.amber.copy(alpha = 0.25f),
                    )
                    AppSoftButton(
                        text = "停止",
                        icon = Icons.Rounded.Stop,
                        onClick = { onAction(machine, "stop") },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        containerColor = c.surfaceMuted,
                        contentColor = c.textSecondary,
                        borderColor = c.border,
                    )
                }
            }
            "suspended" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSoftButton(
                        text = "恢复",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = { onAction(machine, "resume") },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                    )
                    AppSoftButton(
                        text = "重新启动",
                        icon = Icons.Rounded.Refresh,
                        onClick = { onAction(machine, "start") },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        containerColor = c.surfaceMuted,
                        contentColor = c.textSecondary,
                        borderColor = c.border,
                    )
                }
            }
            "stopped", "error" -> {
                AppSoftButton(
                    text = "启动",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onAction(machine, "start") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }
        }
        AppSoftButton(
            text = "删除机器",
            icon = Icons.Rounded.Delete,
            onClick = onDelete,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            height = 44.dp,
            containerColor = c.redSoft,
            contentColor = c.redText,
            borderColor = c.red.copy(alpha = 0.24f),
        )
    }
}

@Composable
private fun CommandCard(
    machine: Machine,
    exec: ExecOutput?,
    busy: Boolean,
    onRun: (String, String) -> Unit,
) {
    val c = LocalAppColors.current
    var command by rememberSaveable(machine.id) { mutableStateOf("") }
    var cwd by rememberSaveable(machine.id) { mutableStateOf("") }
    val running = machine.state == "running"

    InstaSectionCard(
        title = "运行命令",
        icon = Icons.Rounded.Terminal,
        subtitle = if (running) {
            "以登录用户执行 bash -lc，非零退出码仍算成功响应"
        } else {
            "机器未运行，启动后才能执行命令"
        },
    ) {
        AppTextField(
            value = command,
            onValueChange = { command = it },
            modifier = Modifier.fillMaxWidth(),
            label = "命令",
            placeholder = "uname -a && df -h",
            singleLine = false,
            minLines = 3,
            maxLines = 6,
        )
        AppTextField(
            value = cwd,
            onValueChange = { cwd = it },
            modifier = Modifier.fillMaxWidth(),
            label = "工作目录（可选）",
            placeholder = "/data/home",
            singleLine = true,
        )
        AppGradientButton(
            text = if (exec?.running == true) "执行中…" else "运行命令",
            icon = Icons.Rounded.Terminal,
            loading = exec?.running == true,
            enabled = running && command.isNotBlank() && !busy,
            onClick = { onRun(command, cwd) },
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
        )
        exec?.let { ExecOutputCard(it) }
    }
}

@Composable
private fun ExecOutputCard(result: ExecOutput) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    val failed = result.error != null || result.timedOut || (result.exitCode ?: 0) != 0
    val statusLabel = when {
        result.running -> "运行中"
        result.error != null -> "失败"
        result.timedOut -> "超时"
        result.exitCode != null -> "exit ${result.exitCode}"
        else -> "完成"
    }
    val statusFg = when {
        result.running -> c.accentText
        failed -> c.redText
        else -> c.greenText
    }
    val statusBg = when {
        result.running -> c.accentSoft
        failed -> c.redSoft
        else -> c.greenSoft
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surfaceMuted)
            .border(1.dp, c.border, shape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$ ${result.command}",
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = c.textPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            AppPill(
                text = statusLabel,
                container = statusBg,
                contentColor = statusFg,
                dotColor = statusFg,
            )
        }
        if (result.running) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = c.accent,
                trackColor = c.border,
            )
        }
        if (result.truncated) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "输出已截断",
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
        }
        result.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = c.redText,
            )
        }
        if (result.stdout.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            SelectionContainer {
                Text(
                    text = result.stdout.trimEnd(),
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = c.textSecondary,
                    ),
                )
            }
        }
        if (result.stderr.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "stderr",
                style = MaterialTheme.typography.labelSmall,
                color = c.redText,
            )
            Spacer(Modifier.height(3.dp))
            SelectionContainer {
                Text(
                    text = result.stderr.trimEnd(),
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = c.redText,
                    ),
                )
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
    val c = LocalAppColors.current
    val uriHandler = LocalUriHandler.current
    val running = machine.state == "running"

    InstaSectionCard(
        title = "桌面",
        icon = Icons.Rounded.Computer,
        subtitle = "浏览器图形桌面与远程控制",
    ) {
        if (!running) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surfaceMuted)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "机器未运行，启动后可使用桌面。",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
        } else {
            val (statusLabel, statusFg, statusBg) = when {
                desktop == null -> Triple("状态未知", c.textSecondary, c.surfaceMuted)
                desktop.installing -> Triple("安装中", c.accentText, c.accentSoft)
                desktop.failed -> Triple("安装失败", c.redText, c.redSoft)
                desktop.running -> Triple("运行中", c.greenText, c.greenSoft)
                desktop.installed -> Triple("已安装，未启动", c.accentText, c.accentSoft)
                else -> Triple("未安装", c.textSecondary, c.surfaceMuted)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppPill(text = statusLabel, container = statusBg, contentColor = statusFg, dotColor = statusFg)
                desktop?.controller?.let {
                    AppPill(
                        text = "控制权 · ${if (it == "human") "人工" else "Agent"}",
                        container = c.surfaceMuted,
                        contentColor = c.textSecondary,
                    )
                }
            }
            desktop?.hint?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    lineHeight = 19.sp,
                )
            }
            desktop?.controlError?.let {
                AppErrorBanner(message = it, modifier = Modifier.fillMaxWidth())
            }
            desktop?.log?.takeIf { it.isNotBlank() }?.let { log ->
                val logShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(logShape)
                        .background(c.surfaceMuted)
                        .border(1.dp, c.border, logShape)
                        .padding(11.dp),
                ) {
                    Text(
                        text = "桌面日志",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                    )
                    Spacer(Modifier.height(5.dp))
                    SelectionContainer {
                        Text(
                            text = log.takeLast(1200),
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = c.textSecondary,
                            ),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppSoftButton(
                text = "状态",
                onClick = { onAction("status") },
                enabled = running && !busy,
                modifier = Modifier.weight(1f),
                height = 42.dp,
                containerColor = c.surfaceMuted,
                contentColor = c.textSecondary,
                borderColor = c.border,
            )
            AppSoftButton(
                text = "安装",
                onClick = { onAction("install") },
                enabled = running &&
                    !busy &&
                    desktop?.installed != true &&
                    desktop?.installing != true,
                modifier = Modifier.weight(1f),
                height = 42.dp,
                containerColor = c.accentSoft,
                contentColor = c.accentText,
                borderColor = c.accent.copy(alpha = 0.26f),
            )
            AppSoftButton(
                text = "启动",
                onClick = { onAction("start") },
                enabled = running &&
                    !busy &&
                    desktop?.installed == true &&
                    desktop?.running != true &&
                    desktop?.installing != true,
                modifier = Modifier.weight(1f),
                height = 42.dp,
                containerColor = c.accent,
                contentColor = c.onAccent,
                borderColor = c.accent,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppSoftButton(
                text = "接管",
                onClick = { onAction("takeover") },
                enabled = running && !busy && desktop?.running == true,
                modifier = Modifier.weight(1f),
                height = 40.dp,
                containerColor = c.surfaceMuted,
                contentColor = c.textSecondary,
                borderColor = c.border,
            )
            AppSoftButton(
                text = "交还",
                onClick = { onAction("handback") },
                enabled = running && !busy && desktop?.running == true,
                modifier = Modifier.weight(1f),
                height = 40.dp,
                containerColor = c.surfaceMuted,
                contentColor = c.textSecondary,
                borderColor = c.border,
            )
            AppSoftButton(
                text = "观看链接",
                onClick = onLink,
                enabled = running && !busy,
                modifier = Modifier.weight(1f),
                height = 40.dp,
                containerColor = c.accentSoft,
                contentColor = c.accentText,
                borderColor = c.accent.copy(alpha = 0.26f),
            )
        }

        linkUrl?.let { url ->
            val linkShape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(linkShape)
                    .background(c.surfaceMuted)
                    .border(1.dp, c.border, linkShape)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "桌面链接（任何人可打开）",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        text = url,
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = c.textPrimary,
                        ),
                    )
                }
                linkExpiresAt?.let {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "过期时间 ${appFormatTime(it)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppSoftButton(
                        text = "打开",
                        icon = Icons.Rounded.OpenInNew,
                        onClick = { runCatching { uriHandler.openUri(url) } },
                        height = 36.dp,
                    )
                    CopyButton(text = url)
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
    val c = LocalAppColors.current
    val uriHandler = LocalUriHandler.current

    InstaSectionCard(
        title = "公网端口",
        icon = Icons.Rounded.Public,
        subtitle = if (enabled) "给机器里的 HTTP 服务分配 HTTPS 链接" else "服务端未启用公网端口",
    ) {
        lastPort?.tokenUrl?.let { tokenUrl ->
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(c.amberSoft)
                    .border(1.dp, c.amber.copy(alpha = 0.28f), shape)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = c.amber,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "私密端口 ${lastPort.port} 的 tokenUrl 只显示这一次",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.amberText,
                    )
                }
                Spacer(Modifier.height(8.dp))
                SelectionContainer {
                    Text(
                        text = tokenUrl,
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = c.textPrimary,
                        ),
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppSoftButton(
                        text = "打开",
                        icon = Icons.Rounded.OpenInNew,
                        onClick = { runCatching { uriHandler.openUri(tokenUrl) } },
                        height = 36.dp,
                        containerColor = c.amberSoft,
                        contentColor = c.amberText,
                        borderColor = c.amber.copy(alpha = 0.26f),
                    )
                    CopyButton(text = tokenUrl)
                }
            }
        }

        if (ports.isEmpty()) {
            Text(
                text = if (enabled) "还没有发布的端口。" else "服务端未启用公网端口。",
                style = MaterialTheme.typography.bodySmall,
                color = c.textTertiary,
            )
        }

        ports.forEach { port ->
            PortItem(port = port, busy = busy, onUnpublish = onUnpublish)
        }

        AppGradientButton(
            text = "发布端口",
            icon = Icons.Rounded.Add,
            onClick = onPublish,
            enabled = enabled && !busy,
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
        )
    }
}

@Composable
private fun PortItem(
    port: PublicPort,
    busy: Boolean,
    onUnpublish: (Int) -> Unit,
) {
    val c = LocalAppColors.current
    val uriHandler = LocalUriHandler.current
    val shape = RoundedCornerShape(16.dp)
    val private = port.access == "private"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surfaceMuted)
            .border(1.dp, c.border, shape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val tileShape = RoundedCornerShape(13.dp)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(tileShape)
                    .background(c.accentSoft)
                    .border(1.dp, c.accent.copy(alpha = 0.16f), tileShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${port.port}",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.accentText,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = port.name.ifBlank { "未命名服务" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    if (private) {
                        AppPill("私密", c.amberSoft, c.amberText, dotColor = c.amber)
                    } else {
                        AppPill("公开", c.greenSoft, c.greenText, dotColor = c.green)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOfNotNull(
                        port.protocol.uppercase().takeIf { it.isNotBlank() },
                        port.address?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { "端口 ${port.port}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (port.url.isNotBlank()) {
            SelectionContainer {
                Text(
                    text = port.url,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = c.textSecondary,
                    ),
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (port.url.startsWith("https://")) {
                    AppSoftButton(
                        text = "打开",
                        icon = Icons.Rounded.OpenInNew,
                        onClick = { runCatching { uriHandler.openUri(port.url) } },
                        height = 36.dp,
                        containerColor = c.accentSoft,
                        contentColor = c.accentText,
                        borderColor = c.accent.copy(alpha = 0.26f),
                    )
                }
                CopyButton(text = port.url)
                AppSoftButton(
                    text = "取消发布",
                    icon = Icons.Rounded.Delete,
                    onClick = { onUnpublish(port.port) },
                    enabled = !busy,
                    height = 36.dp,
                    containerColor = c.redSoft,
                    contentColor = c.redText,
                    borderColor = c.red.copy(alpha = 0.24f),
                )
            }
        } else {
            Text(
                text = "URL 未配置",
                style = MaterialTheme.typography.bodySmall,
                color = c.textTertiary,
            )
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
    val c = LocalAppColors.current
    InstaSectionCard(
        title = "SSH",
        icon = Icons.Rounded.Key,
        subtitle = "生成临时 SSH token，无需上传公钥；token 只显示一次",
    ) {
        AppSoftButton(
            text = "生成 SSH 登录命令",
            icon = Icons.Rounded.Key,
            onClick = onIssue,
            enabled = machine.state != "deleting" && !busy,
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
        )
        token?.let {
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(c.surfaceMuted)
                    .border(1.dp, c.border, shape)
                    .padding(12.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = it.command,
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = c.textPrimary,
                        ),
                    )
                }
                it.expiresAt?.let { expires ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "过期时间 ${appFormatTime(expires)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                    )
                }
                it.hostKeyFingerprint?.let { fingerprint ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Host key $fingerprint",
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = c.textTertiary,
                        ),
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CopyButton(text = it.command, label = "复制命令")
                    it.moshCommand?.let { mosh ->
                        CopyButton(text = mosh, label = "复制 mosh")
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
    val c = LocalAppColors.current
    val own = snapshots.filter { it.sourceMachineId == machine.id }
    val ready = snapshots.count { it.status == "ready" }

    InstaSectionCard(
        title = "快照",
        icon = Icons.Rounded.PhotoCamera,
        subtitle = "快照保存系统盘与 /data，不包含内存和运行中的程序",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppSoftButton(
                text = "保存快照",
                icon = Icons.Rounded.Save,
                onClick = onSave,
                enabled = !busy,
                modifier = Modifier.weight(1f),
                height = 44.dp,
                containerColor = c.accentSoft,
                contentColor = c.accentText,
                borderColor = c.accent.copy(alpha = 0.26f),
            )
            AppSoftButton(
                text = "恢复快照…",
                icon = Icons.Rounded.Refresh,
                onClick = onRestore,
                enabled = !busy && ready > 0,
                modifier = Modifier.weight(1f),
                height = 44.dp,
                containerColor = c.surfaceMuted,
                contentColor = c.textSecondary,
                borderColor = c.border,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppPill(
                text = "本机快照 ${own.size} 个",
                container = c.surfaceMuted,
                contentColor = c.textSecondary,
            )
            AppPill(
                text = "可用快照 $ready 个",
                container = c.accentSoft,
                contentColor = c.accentText,
            )
        }
        own.take(5).forEach { snapshot ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = snapshot.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SnapshotStatusPill(snapshot.status)
            }
        }
    }
}

@Composable
private fun CopyButton(
    text: String,
    modifier: Modifier = Modifier,
    label: String = "复制",
) {
    val c = LocalAppColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(text) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_800)
            copied = false
        }
    }

    AppSoftButton(
        text = if (copied) "已复制" else label,
        icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
        onClick = {
            clipboard.setText(AnnotatedString(text))
            copied = true
        },
        modifier = modifier,
        height = 36.dp,
        containerColor = if (copied) c.greenSoft else c.surfaceMuted,
        contentColor = if (copied) c.greenText else c.accentText,
        borderColor = if (copied) c.green.copy(alpha = 0.26f) else c.border,
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(26.dp),
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = { Text(text = text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = c.redText),
            ) {
                Text(confirm, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
            ) {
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
    val c = LocalAppColors.current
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
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(26.dp),
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        title = {
            Text(
                text = if (snapshot == null) "新建机器" else "从快照新建",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { value ->
                        name = value.filter {
                            it in 'a'..'z' || it in '0'..'9' || it == '-'
                        }.trimStart('-').take(63)
                    },
                    label = "名称（可选）",
                    placeholder = "box-dev",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (snapshot != null) {
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(c.accentSoft)
                            .border(1.dp, c.accent.copy(alpha = 0.24f), shape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "来源快照：${snapshot.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.accentText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "模板",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            templateIds.forEach { id ->
                                AppChoiceChip(
                                    text = id,
                                    selected = template == id,
                                    onClick = { selectedTemplate = id },
                                )
                            }
                        }
                    }
                }

                if (specs.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "规格",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            specs.forEach { option ->
                                AppChoiceChip(
                                    text = specLabel(option),
                                    selected = option.vcpus == spec.vcpus &&
                                        option.memMiB == spec.memMiB,
                                    onClick = {
                                        selectedSpecVcpus = option.vcpus
                                        selectedSpecMem = option.memMiB
                                    },
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "规格 · ${specLabel(spec)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }

                Text(
                    text = "创建后自动启动。免费计划可用 agent-browser、android、omarchy、ci。",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    lineHeight = 17.sp,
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
                colors = ButtonDefaults.textButtonColors(contentColor = c.accentText),
            ) {
                Text("创建", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
            ) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun PublishPortDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (Int, String, Boolean) -> Unit,
) {
    val c = LocalAppColors.current
    var port by rememberSaveable { mutableStateOf("3000") }
    var name by rememberSaveable { mutableStateOf("") }
    var isPrivate by rememberSaveable { mutableStateOf(false) }
    val value = port.toIntOrNull()
    val valid = value != null && value in 1024..65535

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(26.dp),
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        title = {
            Text(
                text = "发布端口",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit).take(5) },
                    label = "端口",
                    placeholder = "3000",
                    singleLine = true,
                    isError = port.isNotEmpty() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = "名称（可选）",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val switchShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(switchShape)
                        .background(c.surfaceMuted)
                        .border(1.dp, c.border, switchShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = { isPrivate = it },
                        colors = appSwitchColors(c),
                    )
                    Column {
                        Text(
                            text = "私密访问",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "需要 tokenUrl 或 Bearer token 才能访问。",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                            lineHeight = 16.sp,
                        )
                    }
                }
                Text(
                    text = "端口范围 1024-65535。私密 token 只返回一次。",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    lineHeight = 17.sp,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (value != null) onPublish(value, name.trim(), isPrivate) },
                enabled = valid && !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = c.accentText),
            ) {
                Text("发布", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
            ) {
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
    val c = LocalAppColors.current
    var name by rememberSaveable { mutableStateOf(defaultName.take(63)) }
    var rootOnly by rememberSaveable { mutableStateOf(false) }
    val valid = name.length in 1..63 &&
        name.first().isLetterOrDigit() &&
        name.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(26.dp),
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        title = {
            Text(
                text = "保存快照",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField(
                    value = name,
                    onValueChange = { value ->
                        name = value.filter {
                            it in 'a'..'z' || it in '0'..'9' || it == '-'
                        }.trimStart('-').take(63)
                    },
                    label = "快照名称",
                    singleLine = true,
                    isError = name.isNotEmpty() && !valid,
                    modifier = Modifier.fillMaxWidth(),
                )
                val switchShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(switchShape)
                        .background(c.surfaceMuted)
                        .border(1.dp, c.border, switchShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Switch(
                        checked = rootOnly,
                        onCheckedChange = { rootOnly = it },
                        colors = appSwitchColors(c),
                    )
                    Column {
                        Text(
                            text = "仅系统盘",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "不保存 /data 中的数据。",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                        )
                    }
                }
                Text(
                    text = "运行中的机器的快照会异步上传，状态从 pending 变为 ready。",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textTertiary,
                    lineHeight = 17.sp,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, rootOnly) },
                enabled = valid && !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = c.accentText),
            ) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
            ) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun appSwitchColors(c: AppColors) = SwitchDefaults.colors(
    checkedThumbColor = c.onAccent,
    checkedTrackColor = c.accent,
    checkedBorderColor = c.accent,
    uncheckedThumbColor = c.textTertiary,
    uncheckedTrackColor = c.surfaceMuted,
    uncheckedBorderColor = c.borderStrong,
)

@Composable
private fun RestoreSnapshotDialog(
    snapshots: List<Snapshot>,
    onDismiss: () -> Unit,
    onRestore: (Snapshot) -> Unit,
) {
    val c = LocalAppColors.current
    val ready = snapshots.filter { it.status == "ready" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(26.dp),
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        title = {
            Text(
                text = "恢复快照",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val warningShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(warningShape)
                        .background(c.amberSoft)
                        .border(1.dp, c.amber.copy(alpha = 0.24f), warningShape)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = c.amber,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "恢复会覆盖系统盘和 /data，当前数据将丢失。",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.amberText,
                        lineHeight = 18.sp,
                    )
                }
                if (ready.isEmpty()) {
                    Text(
                        text = "没有可用的快照。",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textTertiary,
                    )
                }
                ready.forEach { snapshot ->
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(c.surfaceMuted)
                            .border(1.dp, c.border, shape)
                            .clickable(role = Role.Button) { onRestore(snapshot) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = snapshot.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${snapshot.sourceMachineId} · ${snapshot.createdAt?.let(::appFormatTime).orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.accentText),
            ) {
                Text("关闭", fontWeight = FontWeight.SemiBold)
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
