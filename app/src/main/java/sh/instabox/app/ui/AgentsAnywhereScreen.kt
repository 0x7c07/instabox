@file:OptIn(ExperimentalMaterial3Api::class)

package sh.instabox.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.agentsanywhere.v3.core.AppChannelConfig
import dev.agentsanywhere.v3.core.aap.AapContentPart
import dev.agentsanywhere.v3.core.aap.AapInteraction
import dev.agentsanywhere.v3.core.aap.AapInteractionAction
import dev.agentsanywhere.v3.core.aap.AapSession
import dev.agentsanywhere.v3.core.auth.AuthState
import dev.agentsanywhere.v3.core.generated.ListDevicesResponseDeviceRecord
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AgentsAnywhereScreen(
    onBack: () -> Unit,
    viewModel: AgentsAnywhereViewModel = viewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val signedIn = state.auth is AuthState.SignedIn
    val conversation = state.conversation

    BackHandler {
        when {
            state.pairing != null -> viewModel.cancelPairing()
            !signedIn -> {
                viewModel.cancelDeviceFlow()
                onBack()
            }
            conversation != null -> viewModel.closeSession()
            state.selectedDeviceId != null -> viewModel.closeDevice()
            else -> onBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.auth !is AuthState.SignedIn -> AaSignInScreen(
                state = state,
                viewModel = viewModel,
                onBack = onBack,
            )
            state.selectedDeviceId == null -> AaDevicesScreen(
                state = state,
                viewModel = viewModel,
                onBack = onBack,
            )
            conversation != null -> AaConversationScreen(
                state = state,
                conversation = conversation,
                viewModel = viewModel,
            )
            else -> AaSessionsScreen(
                state = state,
                viewModel = viewModel,
            )
        }

        state.pairing?.let { pairing ->
            AaPairingOverlay(
                pairing = pairing,
                onConfirm = viewModel::confirmPairing,
                onRetry = viewModel::startPairing,
                onCancel = viewModel::cancelPairing,
            )
        }
    }
}

@Composable
private fun AaSignInScreen(
    state: AgentsAnywhereUiState,
    viewModel: AgentsAnywhereViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var serverUrl by rememberSaveable {
        mutableStateOf(AppChannelConfig.current.defaultServerUrl)
    }
    var showLocalLogin by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Agents Anywhere") },
                navigationIcon = {
                    TextButton(
                        onClick = {
                            viewModel.cancelDeviceFlow()
                            onBack()
                        },
                    ) { Text("返回") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Agents Anywhere",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "将这台设备连接到你的工作区。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))

            OutlinedTextField(
                value = serverUrl,
                onValueChange = {
                    serverUrl = it
                    viewModel.clearLoginError()
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("控制服务器地址") },
                supportingText = { Text("Anywhere Cloud 默认 https://v3.agents-anywhere.com/api/control") },
                enabled = state.deviceFlow == null && !state.signingIn,
            )

            Spacer(Modifier.height(16.dp))
            state.loginError?.let { error ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = error,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            val flow = state.deviceFlow
            if (flow != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("设备码登录", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "用手机或电脑浏览器打开授权页，输入下面的设备码并确认。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        SelectionContainer {
                            Text(
                                text = flow.userCode,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 3.sp,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "有效期约 ${(flow.expiresInSeconds / 60).coerceAtLeast(1)} 分钟 · 等待授权…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("device code", flow.userCode),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("复制设备码")
                            }
                            Button(
                                onClick = {
                                    runCatching { uriHandler.openUri(flow.verificationUriComplete) }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("打开授权页面")
                            }
                        }
                        TextButton(onClick = viewModel::cancelDeviceFlow) {
                            Text("取消")
                        }
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.startDeviceFlow(serverUrl) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !state.signingIn,
                ) {
                    if (state.signingIn && !showLocalLogin) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(if (state.signingIn && !showLocalLogin) "正在获取设备码…" else "设备码登录")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "推荐 · 支持 Anywhere Cloud 与自建服务器",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = { showLocalLogin = !showLocalLogin },
                enabled = state.deviceFlow == null,
            ) {
                Text(if (showLocalLogin) "收起邮箱密码登录" else "使用邮箱密码登录（自建服务器）")
            }

            if (showLocalLogin && state.deviceFlow == null) {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        viewModel.clearLoginError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("邮箱") },
                    enabled = !state.signingIn,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        viewModel.clearLoginError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !state.signingIn,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { viewModel.signInWithPassword(serverUrl, email, password) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    enabled = !state.signingIn && email.isNotBlank() && password.isNotEmpty(),
                ) {
                    if (state.signingIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(if (state.signingIn) "登录中…" else "登录")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Anywhere Cloud 使用 OIDC 登录，请使用设备码登录；邮箱密码适用于启用了本地认证的自建服务器。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "登录令牌与端到端加密身份由 Android Keystore 加密保存在本机，不会上传到 InstaBox。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AaDevicesScreen(
    state: AgentsAnywhereUiState,
    viewModel: AgentsAnywhereViewModel,
    onBack: () -> Unit,
) {
    val user = (state.auth as? AuthState.SignedIn)?.user
    LaunchedEffect(Unit) {
        if (state.devices.isEmpty() && !state.devicesLoading && state.devicesError == null) {
            viewModel.loadDevices()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Agents Anywhere")
                        user?.let {
                            Text(
                                text = it.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } },
                actions = {
                    TextButton(
                        onClick = viewModel::loadDevices,
                        enabled = !state.devicesLoading,
                    ) {
                        Text(if (state.devicesLoading) "刷新中…" else "刷新")
                    }
                    TextButton(onClick = viewModel::signOut) { Text("退出") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AaNoticeBanner(state.notice, viewModel::dismissNotice)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    state.devicesLoading && state.devices.isEmpty() -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    state.devicesError != null && state.devices.isEmpty() -> {
                        AaErrorState(
                            message = state.devicesError,
                            onRetry = viewModel::loadDevices,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    state.devices.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("还没有已连接的设备", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "在电脑上启动 Agents Anywhere Connector 并登录同一账号后刷新。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            state.devicesError?.let { message ->
                                item(key = "error") {
                                    AaInlineError(message = message, onRetry = viewModel::loadDevices)
                                }
                            }
                            items(state.devices, key = { it.id }) { device ->
                                AaDeviceCard(device = device, onClick = { viewModel.openDevice(device.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AaDeviceCard(
    device: ListDevicesResponseDeviceRecord,
    onClick: () -> Unit,
) {
    val online = device.presence.equals("online", ignoreCase = true)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (online) Color(0xFF2EB67D) else MaterialTheme.colorScheme.outline,
                        ),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (online) "在线" else device.presence.ifBlank { "离线" },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (online) Color(0xFF2EB67D) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = listOf(
                    device.platform.ifBlank { "unknown" },
                    if (device.modeHint == "encrypted") "端到端加密" else "普通模式",
                    "v${device.connectorVersion}",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val runtimeText = device.summary?.runtimes.orEmpty().joinToString(" / ")
            if (runtimeText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "运行环境：$runtimeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val summary = device.summary
            val active = summary?.activeSessions
            val approvals = summary?.pendingApprovals
            if (active != null || approvals != null) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    active?.let {
                        AaInfoChip("活跃会话 $it")
                    }
                    approvals?.takeIf { it > 0 }?.let {
                        AaInfoChip("待审批 $it", emphasize = true)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "最近活跃 ${formatAaTime(device.lastSeenAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AaSessionsScreen(
    state: AgentsAnywhereUiState,
    viewModel: AgentsAnywhereViewModel,
) {
    val device = state.devices.firstOrNull { it.id == state.selectedDeviceId }
    val requiresPairing = state.sessionsError?.contains("端到端配对") == true
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = device?.name ?: "会话",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Agents Anywhere · ${device?.platform ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { TextButton(onClick = viewModel::closeDevice) { Text("返回") } },
                actions = {
                    TextButton(
                        onClick = viewModel::refreshSessions,
                        enabled = !state.sessionsLoading && !requiresPairing,
                    ) {
                        Text(if (state.sessionsLoading) "刷新中…" else "刷新")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AaNoticeBanner(state.notice, viewModel::dismissNotice)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    requiresPairing -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("端到端加密设备", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "这台设备使用端到端加密，首次连接前需要在设备端确认 8 位配对码。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(onClick = viewModel::startPairing) {
                                Text("开始端到端配对")
                            }
                        }
                    }
                    state.sessionsLoading && state.sessions.isEmpty() -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    state.sessionsError != null && state.sessions.isEmpty() -> {
                        AaErrorState(
                            message = state.sessionsError,
                            onRetry = viewModel::refreshSessions,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    state.sessions.isEmpty() -> {
                        Text(
                            text = "该设备暂无会话",
                            modifier = Modifier.align(Alignment.Center),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            state.sessionsError?.let { message ->
                                item(key = "error") {
                                    AaInlineError(message = message, onRetry = viewModel::refreshSessions)
                                }
                            }
                            items(state.sessions, key = { it.id }) { session ->
                                AaSessionCard(
                                    session = session,
                                    onClick = { viewModel.openSession(session) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AaSessionCard(
    session: AapSession,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (session.isUnread) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = session.title.ifBlank { session.id },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.isPinned) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "置顶",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AaInfoChip(session.agent.title ?: session.agent.id)
                AaStatusText(session.status)
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatAaTime(session.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            session.cwd?.takeIf { it.isNotBlank() }?.let { cwd ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = cwd,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val pending = session.pendingInteractionCount ?: 0
            if (pending > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "等待审批 $pending 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AaConversationScreen(
    state: AgentsAnywhereUiState,
    conversation: AaConversationUi,
    viewModel: AgentsAnywhereViewModel,
) {
    val session = conversation.session
    val uriHandler = LocalUriHandler.current
    val listState = rememberLazyListState()
    val itemsCount = conversation.turns.sumOf { it.items.size }

    LaunchedEffect(
        itemsCount,
        conversation.turns.lastOrNull()?.items?.lastOrNull()?.id,
        conversation.turns.lastOrNull()?.status,
    ) {
        val lastIndex = conversation.turns.sumOf { it.items.size } - 1
        if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex)
        }
    }
    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            delay(3_500)
            viewModel.dismissNotice()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = session?.title?.ifBlank { "会话" } ?: "会话",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = session?.agent?.let { it.title ?: it.id } ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (session != null) {
                                Text(
                                    text = " · ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = statusLabel(session.status),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor(session.status),
                                )
                            }
                        }
                    }
                },
                navigationIcon = { TextButton(onClick = viewModel::closeSession) { Text("返回") } },
                actions = {
                    if (conversation.running) {
                        TextButton(onClick = viewModel::interruptSession) { Text("中断") }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            AaNoticeBanner(state.notice, viewModel::dismissNotice)
            val topError = conversation.error ?: conversation.loadError
            if (topError != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = topError,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = viewModel::retryConversation) {
                            Text("重试")
                        }
                    }
                }
            }
            if (conversation.loadState == "loading" && conversation.turns.isEmpty()) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (conversation.turns.isEmpty()) {
                    Text(
                        text = when {
                            conversation.loadState == "loading" -> "正在加载会话…"
                            conversation.loadState == "failed" -> "会话历史加载失败"
                            else -> "还没有消息，发送第一条指令开始对话。"
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        conversation.turns.forEach { turn ->
                            items(turn.items, key = { it.id }) { item ->
                                AaTimelineItemRow(item)
                            }
                        }
                    }
                }
            }

            if (conversation.queued.isNotEmpty()) {
                Text(
                    text = "队列中有 ${conversation.queued.size} 条待发消息",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val activeInteractions = conversation.interactions.sortedByDescending { it.blocking }
            if (activeInteractions.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    activeInteractions.forEach { interaction ->
                        AaInteractionCard(
                            interaction = interaction,
                            onRespond = { actionId, input ->
                                viewModel.respondInteraction(interaction.id, actionId, input)
                            },
                            onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
                        )
                    }
                }
            }

            AaComposer(
                sessionId = session?.id.orEmpty(),
                enabled = !conversation.sending,
                sending = conversation.sending,
                onSend = { text, onSent -> viewModel.sendMessage(text, onSent) },
            )
        }
    }
}

@Composable
private fun AaTimelineItemRow(item: AaTimelineItemUi) {
    when {
        item.type == "user" -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.widthIn(max = 320.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        val text = item.parts.joinToString("\n") { it.displayText() }.ifBlank {
                            item.text.orEmpty()
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
        item.type == "message" -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    val text = item.parts.joinToString("\n") { it.displayText() }.ifBlank {
                        item.text.orEmpty()
                    }
                    if (text.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
        item.type == "thinking" -> {
            val text = item.text?.takeIf { it.isNotBlank() } ?: return
            Text(
                text = "思考 · $text",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item.type == "tool" -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.title?.ifBlank { "工具调用" } ?: "工具调用",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        item.kind?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = toolStatusLabel(item.status),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor(item.status),
                        )
                    }
                    val body = item.output?.takeIf { it.isNotBlank() } ?: item.input?.takeIf { it.isNotBlank() }
                    if (body != null) {
                        Spacer(Modifier.height(6.dp))
                        SelectionContainer {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        item.type == "slot_ref" -> {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "子任务 · ${item.title.orEmpty()}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item.type == "notice" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = item.title ?: item.kind ?: "提示",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                item.detail?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        else -> {
            val fallback = item.title ?: item.text
            if (!fallback.isNullOrBlank()) {
                Text(
                    text = fallback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AaInteractionCard(
    interaction: AapInteraction,
    onRespond: (actionId: String, input: JsonElement?) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    var pendingConfirm by remember(interaction.id) { mutableStateOf<AapInteractionAction?>(null) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (interaction.blocking) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = interaction.title.ifBlank { interaction.role },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                interaction.badge?.label?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            interaction.summary?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (interaction.metrics?.isNotEmpty() == true) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = interaction.metrics.joinToString(" · ") { "${it.label} ${it.value}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            interaction.actions.forEach { action ->
                when (action.kind) {
                    "button" -> {
                        val isDestructive = action.tone == "danger" || action.tone == "warning"
                        val label = action.label.ifBlank { action.id }
                        if (isDestructive) {
                            OutlinedButton(
                                onClick = {
                                    if (action.confirm != null) pendingConfirm = action
                                    else onRespond(action.id, null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(label) }
                        } else {
                            Button(
                                onClick = {
                                    if (action.confirm != null) pendingConfirm = action
                                    else onRespond(action.id, null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(label) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    "text_input" -> {
                        AaTextInputAction(action = action, onRespond = onRespond)
                    }
                    "open_url" -> {
                        action.url?.takeIf { it.isNotBlank() }?.let { url ->
                            OutlinedButton(
                                onClick = { onOpenUrl(url) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(action.label.ifBlank { "打开授权页面" })
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    "form" -> {
                        AaFormAction(action = action, onRespond = onRespond)
                    }
                }
            }
        }
    }
    pendingConfirm?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text(action.label.ifBlank { "确认操作" }) },
            text = { Text(action.confirm.orEmpty()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingConfirm = null
                        onRespond(action.id, null)
                    },
                ) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun AaTextInputAction(
    action: AapInteractionAction,
    onRespond: (String, JsonElement?) -> Unit,
) {
    var value by remember(action.id) { mutableStateOf(action.initialValue.orEmpty()) }
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(action.label.ifBlank { "输入反馈" }) },
            placeholder = action.placeholder?.let { { Text(it) } },
            minLines = if (action.multiline == true) 2 else 1,
        )
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { onRespond(action.id, JsonPrimitive(value)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = value.isNotBlank(),
        ) {
            Text(action.submitLabel?.ifBlank { action.label } ?: "提交")
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun AaFormAction(
    action: AapInteractionAction,
    onRespond: (String, JsonElement?) -> Unit,
) {
    val fields = action.fields.orEmpty()
    val textValues = remember(action.id) { mutableStateMapOf<String, String>() }
    val selections = remember(action.id) { mutableStateMapOf<String, String>() }
    val multiValues = remember(action.id) { mutableStateMapOf<String, List<String>>() }
    LaunchedEffect(action.id) {
        fields.forEach { field ->
            if (field.input.type == "single_select") {
                field.input.defaultValue?.let { selections[field.id] = it }
            }
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = action.label.ifBlank { "填写表单" },
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(6.dp))
        fields.forEach { field ->
            when (field.input.type) {
                "single_select", "multi_select" -> {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    field.input.options.orEmpty().forEach { option ->
                        val selected = if (field.input.type == "multi_select") {
                            multiValues[field.id]?.contains(option.value) == true
                        } else {
                            selections[field.id] == option.value
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (field.input.type == "multi_select") {
                                    val current = multiValues[field.id].orEmpty()
                                    multiValues[field.id] = if (option.value in current) {
                                        current - option.value
                                    } else {
                                        current + option.value
                                    }
                                } else {
                                    selections[field.id] = option.value
                                }
                            },
                            label = { Text(option.label.ifBlank { option.value }) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                        )
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = textValues[field.id].orEmpty(),
                        onValueChange = { textValues[field.id] = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        label = { Text(field.label) },
                        placeholder = field.input.placeholder?.let { { Text(it) } },
                        visualTransformation = if (field.input.secret == true) {
                            PasswordVisualTransformation()
                        } else {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        },
                        singleLine = true,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                val input = buildJsonObject {
                    fields.forEach { field ->
                        when (field.input.type) {
                            "multi_select" -> {
                                val values = multiValues[field.id].orEmpty()
                                put(field.id, JsonArray(values.map { JsonPrimitive(it) }))
                            }
                            "single_select" -> {
                                selections[field.id]?.let { put(field.id, JsonPrimitive(it)) }
                            }
                            else -> {
                                textValues[field.id]?.takeIf { it.isNotEmpty() }?.let {
                                    put(field.id, JsonPrimitive(it))
                                }
                            }
                        }
                    }
                }
                onRespond(action.id, input)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(action.submitLabel?.ifBlank { "提交" } ?: "提交")
        }
    }
}

@Composable
private fun AaComposer(
    sessionId: String,
    enabled: Boolean,
    sending: Boolean,
    onSend: (String, () -> Unit) -> Unit,
) {
    var draft by rememberSaveable(sessionId) { mutableStateOf("") }
    Surface(
        tonalElevation = 2.dp,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("发送消息给 Agent…") },
                maxLines = 5,
                enabled = enabled,
            )
            Button(
                onClick = {
                    val text = draft
                    onSend(text) { draft = "" }
                },
                enabled = enabled && draft.isNotBlank(),
                modifier = Modifier.height(56.dp),
            ) {
                Text(if (sending) "发送中…" else "发送")
            }
        }
    }
}

@Composable
private fun AaPairingOverlay(
    pairing: AaPairingUi,
    onConfirm: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("端到端加密配对") },
                    navigationIcon = { TextButton(onClick = onCancel) { Text("取消") } },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = pairing.deviceName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(22.dp))
                when (pairing.phase) {
                    "starting", "waiting_host" -> {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = if (pairing.phase == "starting") {
                                "正在向设备发起配对请求…"
                            } else {
                                "请在这台设备上允许配对请求，等待设备返回配对码。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    "confirm_code" -> {
                        Text(
                            text = "请确认设备屏幕上显示的配对码与下面一致：",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        SelectionContainer {
                            Text(
                                text = pairing.sasCode.orEmpty(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 4.sp,
                            )
                        }
                        pairing.fingerprint?.let {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = onConfirm,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("确认一致并继续") }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onCancel) { Text("取消配对") }
                    }
                    "confirming" -> {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "等待设备端确认并验证加密连接…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        Text(
                            text = pairing.error ?: "配对失败",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("重新发起配对") }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onCancel) { Text("关闭") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AaNoticeBanner(notice: String?, onDismiss: () -> Unit) {
    if (notice == null) return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onDismiss),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = notice,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun AaErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry) { Text("重试") }
    }
}

@Composable
private fun AaInlineError(message: String, onRetry: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onRetry) { Text("重试") }
        }
    }
}

@Composable
private fun AaInfoChip(text: String, emphasize: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (emphasize) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasize) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun AaStatusText(status: String) {
    Text(
        text = statusLabel(status),
        style = MaterialTheme.typography.labelSmall,
        color = statusColor(status),
    )
}

@Composable
private fun statusColor(status: String?): Color = when (status) {
    "running", "in_progress" -> Color(0xFF2EB67D)
    "waiting_interaction", "pending" -> Color(0xFFD99A2B)
    "error", "failed" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun statusLabel(status: String?): String = when (status) {
    "idle" -> "空闲"
    "running" -> "运行中"
    "in_progress" -> "进行中"
    "waiting_interaction" -> "等待交互"
    "pending" -> "等待中"
    "completed" -> "已完成"
    "failed" -> "失败"
    "error" -> "出错"
    "interrupted" -> "已中断"
    else -> status?.takeIf { it.isNotBlank() } ?: "未知"
}

private fun toolStatusLabel(status: String?): String = when (status) {
    "pending" -> "等待"
    "in_progress" -> "执行中"
    "completed" -> "完成"
    "failed" -> "失败"
    else -> status?.takeIf { it.isNotBlank() } ?: ""
}

private fun AapContentPart.displayText(): String = when (type) {
    "text", "snippet" -> text.orEmpty()
    "file_ref" -> buildString {
        append("文件 ")
        append(label?.takeIf { it.isNotBlank() } ?: path.orEmpty())
        startLine?.let {
            append(":")
            append(it)
            endLine?.let { end -> append("-").append(end) }
        }
    }
    "attachment" -> "附件 ${name?.takeIf { it.isNotBlank() } ?: path.orEmpty()}"
    else -> text ?: path ?: name ?: ""
}

private fun formatAaTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "—"
    return runCatching {
        val instant = Instant.parse(raw)
        DateTimeFormatter.ofPattern("MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(instant)
    }.getOrDefault(raw)
}
