@file:OptIn(ExperimentalMaterial3Api::class)

package sh.instabox.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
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
import java.time.Duration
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

    AgentsAnywhereTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            AaBackdrop()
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
}

@Composable
private fun AaSignInScreen(
    state: AgentsAnywhereUiState,
    viewModel: AgentsAnywhereViewModel,
    onBack: () -> Unit,
) {
    val c = LocalAaColors.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var serverUrl by rememberSaveable { mutableStateOf(AppChannelConfig.current.defaultServerUrl) }
    var showLocalLogin by rememberSaveable { mutableStateOf(false) }
    var showServer by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            AaIconActionButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = {
                    viewModel.cancelDeviceFlow()
                    onBack()
                },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 10.dp, bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AaBrandMark(size = 78.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Agents Anywhere",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                letterSpacing = (-0.6).sp,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "把你的工作区装进口袋",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
            )
            Spacer(Modifier.height(28.dp))

            AaCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                padding = PaddingValues(20.dp),
            ) {
                state.loginError?.let { error ->
                    AaErrorBanner(message = error, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                }

                val flow = state.deviceFlow
                if (flow != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AaIconTile(
                            icon = Icons.Rounded.QrCode2,
                            tint = c.accent,
                            container = c.accentSoft,
                            size = 42.dp,
                            corner = 14.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "浏览器授权登录",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "在手机或电脑浏览器中确认授权",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    val codeShape = RoundedCornerShape(20.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(codeShape)
                            .background(c.surface)
                            .border(1.dp, c.borderStrong, codeShape)
                            .padding(horizontal = 12.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "设备码",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                            letterSpacing = 1.4.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        SelectionContainer {
                            Text(
                                text = flow.userCode,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 34.sp,
                                    letterSpacing = 4.sp,
                                    color = c.textPrimary,
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(4.dp)
                                .clip(CircleShape),
                            color = c.accent,
                            trackColor = c.surfaceMuted,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "等待授权 · 有效期约 ${(flow.expiresInSeconds / 60).coerceAtLeast(1)} 分钟",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    AaGradientButton(
                        text = "打开授权页面",
                        icon = Icons.Rounded.OpenInNew,
                        onClick = { runCatching { uriHandler.openUri(flow.verificationUriComplete) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AaSoftButton(
                            text = if (copied) "已复制" else "复制设备码",
                            icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            onClick = {
                                runCatching {
                                    context.getSystemService(ClipboardManager::class.java)
                                        ?.setPrimaryClip(ClipData.newPlainText("device code", flow.userCode))
                                }
                                copied = true
                            },
                            modifier = Modifier.weight(1f),
                            containerColor = if (copied) c.greenSoft else null,
                            contentColor = if (copied) c.greenText else null,
                            borderColor = if (copied) c.green.copy(alpha = 0.26f) else null,
                        )
                        AaSoftButton(
                            text = "取消",
                            onClick = viewModel::cancelDeviceFlow,
                            modifier = Modifier.weight(1f),
                            containerColor = c.surfaceMuted,
                            contentColor = c.textSecondary,
                            borderColor = c.border,
                        )
                    }
                } else {
                    AaGradientButton(
                        text = if (state.signingIn) "正在获取设备码…" else "使用设备码登录",
                        icon = Icons.Rounded.QrCode2,
                        loading = state.signingIn,
                        enabled = !state.signingIn,
                        onClick = { viewModel.startDeviceFlow(serverUrl) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "推荐 · 通过浏览器完成 OIDC 安全授权，支持 Anywhere Cloud 与自建服务器",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(Modifier.weight(1f), color = c.border)
                        Text(
                            text = "或",
                            modifier = Modifier.padding(horizontal = 12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                        )
                        HorizontalDivider(Modifier.weight(1f), color = c.border)
                    }
                    Spacer(Modifier.height(16.dp))
                    AaSoftButton(
                        text = if (showLocalLogin) "收起邮箱密码登录" else "使用邮箱密码登录",
                        icon = if (showLocalLogin) Icons.Rounded.ExpandLess else Icons.Rounded.AlternateEmail,
                        onClick = { showLocalLogin = !showLocalLogin },
                        enabled = !state.signingIn,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = c.surfaceMuted,
                        contentColor = c.textSecondary,
                        borderColor = c.border,
                    )

                    if (showLocalLogin) {
                        Spacer(Modifier.height(14.dp))
                        AaTextField(
                            value = serverUrl,
                            onValueChange = {
                                serverUrl = it
                                viewModel.clearLoginError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = "控制服务器",
                            supportingText = "Anywhere Cloud 默认 https://v3.agents-anywhere.com/api/control",
                            enabled = !state.signingIn,
                            leadingIcon = Icons.Rounded.Dns,
                        )
                        Spacer(Modifier.height(10.dp))
                        AaTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                viewModel.clearLoginError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = "邮箱",
                            enabled = !state.signingIn,
                            leadingIcon = Icons.Rounded.Email,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        AaTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                viewModel.clearLoginError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = "密码",
                            enabled = !state.signingIn,
                            leadingIcon = Icons.Rounded.Lock,
                            trailingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) { showPassword = !showPassword },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                        tint = c.textTertiary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) {
                                androidx.compose.ui.text.input.VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                        )
                        Spacer(Modifier.height(12.dp))
                        AaGradientButton(
                            text = if (state.signingIn) "登录中…" else "登录",
                            loading = state.signingIn,
                            enabled = !state.signingIn && email.isNotBlank() && password.isNotEmpty(),
                            onClick = { viewModel.signInWithPassword(serverUrl, email, password) },
                            modifier = Modifier.fillMaxWidth(),
                            height = 48.dp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Anywhere Cloud 使用 OIDC 登录；邮箱密码适用于启用了本地认证的自建服务器。",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                            lineHeight = 17.sp,
                        )
                    } else {
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = c.border)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button) { showServer = !showServer }
                                .padding(horizontal = 4.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = c.textTertiary,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "控制服务器",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                )
                                Text(
                                    text = aaShortHost(serverUrl),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = if (showServer) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showServer) "收起服务器设置" else "展开服务器设置",
                                tint = c.textTertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        AnimatedVisibility(visible = showServer) {
                            Column {
                                Spacer(Modifier.height(6.dp))
                                AaTextField(
                                    value = serverUrl,
                                    onValueChange = {
                                        serverUrl = it
                                        viewModel.clearLoginError()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = "服务器地址",
                                    supportingText = "Anywhere Cloud 默认 https://v3.agents-anywhere.com/api/control",
                                    enabled = !state.signingIn,
                                    leadingIcon = Icons.Rounded.Dns,
                                )
                            }
                        }
                    }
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
                    text = "登录令牌与端到端身份由 Android Keystore 加密保存在本机",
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
private fun AaDevicesScreen(
    state: AgentsAnywhereUiState,
    viewModel: AgentsAnywhereViewModel,
    onBack: () -> Unit,
) {
    val c = LocalAaColors.current
    val auth = state.auth as? AuthState.SignedIn
    val user = auth?.user
    val onlineCount = state.devices.count { it.presence.equals("online", ignoreCase = true) }
    val activeTotal = state.devices.sumOf { it.summary?.activeSessions ?: 0L }
    val pendingTotal = state.devices.sumOf { it.summary?.pendingApprovals ?: 0L }

    LaunchedEffect(Unit) {
        if (state.devices.isEmpty() && !state.devicesLoading && state.devicesError == null) {
            viewModel.loadDevices()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AaTopBar(
            title = "Agents Anywhere",
            subtitle = user?.label ?: "工作区",
            subtitleDotColor = when {
                onlineCount > 0 -> c.green
                state.devices.isNotEmpty() -> c.textTertiary
                else -> null
            },
            onBack = onBack,
            actions = {
                AaIconActionButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "刷新设备",
                    onClick = viewModel::loadDevices,
                    enabled = !state.devicesLoading,
                    loading = state.devicesLoading,
                )
                AaIconActionButton(
                    icon = Icons.Rounded.Logout,
                    contentDescription = "退出登录",
                    onClick = viewModel::signOut,
                    tint = c.textSecondary,
                )
            },
        )
        AaNoticeBanner(state.notice, viewModel::dismissNotice)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                state.devicesLoading && state.devices.isEmpty() -> {
                    AaLoadingState(
                        text = "正在同步设备…",
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                state.devicesError != null && state.devices.isEmpty() -> {
                    AaErrorState(
                        message = state.devicesError,
                        onRetry = viewModel::loadDevices,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                state.devices.isEmpty() -> {
                    AaEmptyState(
                        icon = Icons.Rounded.Devices,
                        title = "还没有已连接的设备",
                        message = "在电脑上启动 Agents Anywhere Connector 并登录同一账号，然后刷新设备列表。",
                        actionText = "刷新设备",
                        onAction = viewModel::loadDevices,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "hero") {
                            AaWorkspaceHero(
                                userLabel = user?.label ?: "工作区",
                                userEmail = user?.email,
                                serverHost = aaShortHost(auth?.serverUrl.orEmpty()),
                                online = onlineCount,
                                total = state.devices.size,
                                activeSessions = activeTotal,
                                pendingApprovals = pendingTotal,
                            )
                        }
                        item(key = "section") {
                            AaSectionHeader(
                                title = "我的设备",
                                trailing = "共 ${state.devices.size} 台",
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        state.devicesError?.let { message ->
                            item(key = "error") {
                                AaErrorBanner(
                                    message = message,
                                    modifier = Modifier.fillMaxWidth(),
                                    onRetry = viewModel::loadDevices,
                                )
                            }
                        }
                        items(state.devices, key = { it.id }) { device ->
                            AaDeviceCard(
                                device = device,
                                onClick = { viewModel.openDevice(device.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AaWorkspaceHero(
    userLabel: String,
    userEmail: String?,
    serverHost: String,
    online: Int,
    total: Int,
    activeSessions: Long,
    pendingApprovals: Long,
) {
    val c = LocalAaColors.current
    val shape = RoundedCornerShape(26.dp)
    val initial = userLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    val subtitle = listOfNotNull(
        userEmail?.takeIf { it.isNotBlank() },
        serverHost.takeIf { it.isNotBlank() }?.let { "服务器 $it" },
    ).joinToString(" · ")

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
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(c.gradStart, c.gradEnd)))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = c.onGradient,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "工作区概览",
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
                AaHeroStat("$online/$total", "在线设备", Modifier.weight(1f))
                AaHeroStat("$activeSessions", "活跃会话", Modifier.weight(1f))
                AaHeroStat(
                    value = "$pendingApprovals",
                    label = "待审批",
                    modifier = Modifier.weight(1f),
                    highlight = pendingApprovals > 0,
                )
            }
        }
    }
}

@Composable
private fun AaHeroStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val c = LocalAaColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.surfaceElevated.copy(alpha = if (c.dark) 0.46f else 0.74f))
            .border(1.dp, c.border, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (highlight) c.amberText else c.textPrimary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun AaDeviceCard(
    device: ListDevicesResponseDeviceRecord,
    onClick: () -> Unit,
) {
    val c = LocalAaColors.current
    val online = device.presence.equals("online", ignoreCase = true)
    val encrypted = device.modeHint == "encrypted"
    val platform = device.platform.lowercase()
    val icon = if (platform == "android" || platform == "ios") {
        Icons.Rounded.Smartphone
    } else {
        Icons.Rounded.Computer
    }
    val runtimeText = device.summary?.runtimes.orEmpty().joinToString(" / ")
    val active = device.summary?.activeSessions
    val approvals = device.summary?.pendingApprovals

    AaCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(16.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AaIconTile(
                icon = icon,
                tint = if (online) c.accent else c.textSecondary,
                container = if (online) c.accentSoft else c.surfaceMuted,
                size = 50.dp,
                corner = 17.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOf(
                        platformLabel(device.platform),
                        "Connector v${device.connectorVersion}",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            AaPill(
                text = if (online) "在线" else "离线",
                container = if (online) c.greenSoft else c.surfaceMuted,
                contentColor = if (online) c.greenText else c.textSecondary,
                dotColor = if (online) c.green else c.textTertiary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AaPill(
                text = if (encrypted) "端到端加密" else "普通模式",
                container = if (encrypted) c.accentSoft else c.surfaceMuted,
                contentColor = if (encrypted) c.accentText else c.textSecondary,
                icon = if (encrypted) Icons.Rounded.Lock else Icons.Rounded.Shield,
            )
            if (runtimeText.isNotBlank()) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = c.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = runtimeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (active != null || (approvals != null && approvals > 0)) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                active?.let {
                    AaMetricChip(
                        icon = Icons.Rounded.Chat,
                        text = "$it 个活跃会话",
                        contentColor = c.accentText,
                        containerColor = c.accentSoft,
                    )
                }
                approvals?.takeIf { it > 0 }?.let {
                    AaMetricChip(
                        icon = Icons.Rounded.HourglassEmpty,
                        text = "$it 项待审批",
                        contentColor = c.amberText,
                        containerColor = c.amberSoft,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "最近活跃 ${formatAaTime(device.lastSeenAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AaSessionsScreen(
    state: AgentsAnywhereUiState,
    viewModel: AgentsAnywhereViewModel,
) {
    val c = LocalAaColors.current
    val device = state.devices.firstOrNull { it.id == state.selectedDeviceId }
    val requiresPairing = state.sessionsError?.contains("端到端配对") == true
    val deviceOnline = device?.presence.equals("online", ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AaTopBar(
            title = device?.name ?: "会话",
            subtitle = device?.let {
                "${platformLabel(it.platform)} · ${modeLabel(it.modeHint)}"
            } ?: "Agents Anywhere",
            subtitleDotColor = device?.let { if (deviceOnline) c.green else c.textTertiary },
            onBack = viewModel::closeDevice,
            actions = {
                AaIconActionButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "刷新会话",
                    onClick = viewModel::refreshSessions,
                    enabled = !state.sessionsLoading && !requiresPairing,
                    loading = state.sessionsLoading,
                )
            },
        )
        AaNoticeBanner(state.notice, viewModel::dismissNotice)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                requiresPairing -> {
                    AaPairingRequiredCard(
                        onStart = viewModel::startPairing,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                state.sessionsLoading && state.sessions.isEmpty() -> {
                    AaLoadingState(
                        text = "正在同步会话…",
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                state.sessionsError != null && state.sessions.isEmpty() -> {
                    AaErrorState(
                        message = state.sessionsError,
                        onRetry = viewModel::refreshSessions,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                state.sessions.isEmpty() -> {
                    AaEmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "暂无会话",
                        message = "这台设备还没有 Agent 会话。",
                        actionText = "刷新会话",
                        onAction = viewModel::refreshSessions,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        device?.let { item(key = "device") { AaDeviceSummaryStrip(device) } }
                        item(key = "section") {
                            AaSectionHeader(
                                title = "最近会话",
                                trailing = "${state.sessions.size} 个",
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        state.sessionsError?.let { message ->
                            item(key = "error") {
                                AaErrorBanner(
                                    message = message,
                                    modifier = Modifier.fillMaxWidth(),
                                    onRetry = viewModel::refreshSessions,
                                )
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

@Composable
private fun AaPairingRequiredCard(
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAaColors.current
    AaCard(
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 380.dp),
        shape = RoundedCornerShape(28.dp),
        padding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AaIconTile(
                icon = Icons.Rounded.Lock,
                tint = c.accent,
                container = c.accentSoft,
                size = 66.dp,
                corner = 22.dp,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "端到端加密设备",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "这台设备开启了端到端加密。首次连接前，需要在设备端确认 8 位配对码。",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(20.dp))
            AaGradientButton(
                text = "开始端到端配对",
                icon = Icons.Rounded.LockOpen,
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AaDeviceSummaryStrip(device: ListDevicesResponseDeviceRecord) {
    val c = LocalAaColors.current
    val online = device.presence.equals("online", ignoreCase = true)
    val encrypted = device.modeHint == "encrypted"
    val platform = device.platform.lowercase()
    val icon = if (platform == "android" || platform == "ios") {
        Icons.Rounded.Smartphone
    } else {
        Icons.Rounded.Computer
    }
    val runtimeText = device.summary?.runtimes.orEmpty().joinToString(" / ")
    val active = device.summary?.activeSessions
    val approvals = device.summary?.pendingApprovals

    AaCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AaIconTile(
                icon = icon,
                tint = if (online) c.accent else c.textSecondary,
                container = if (online) c.accentSoft else c.surfaceMuted,
                size = 42.dp,
                corner = 14.dp,
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AaPill(
                        text = if (online) "在线" else "离线",
                        container = if (online) c.greenSoft else c.surfaceMuted,
                        contentColor = if (online) c.greenText else c.textSecondary,
                        dotColor = if (online) c.green else c.textTertiary,
                    )
                    Spacer(Modifier.width(7.dp))
                    AaPill(
                        text = if (encrypted) "端到端加密" else "普通模式",
                        container = if (encrypted) c.accentSoft else c.surfaceMuted,
                        contentColor = if (encrypted) c.accentText else c.textSecondary,
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = buildString {
                        append("Connector v${device.connectorVersion}")
                        if (runtimeText.isNotBlank()) append(" · $runtimeText")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (active != null || (approvals != null && approvals > 0)) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                active?.let {
                    AaMetricChip(
                        icon = Icons.Rounded.Chat,
                        text = "$it 个活跃会话",
                        contentColor = c.accentText,
                        containerColor = c.accentSoft,
                    )
                }
                approvals?.takeIf { it > 0 }?.let {
                    AaMetricChip(
                        icon = Icons.Rounded.HourglassEmpty,
                        text = "$it 项待审批",
                        contentColor = c.amberText,
                        containerColor = c.amberSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun AaAgentAvatar(
    label: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 42.dp,
) {
    val letter = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    val palette = remember {
        listOf(
            Color(0xFF3B82F6),
            Color(0xFF06B6D4),
            Color(0xFF8B5CF6),
            Color(0xFF10B981),
            Color(0xFFEC4899),
        )
    }
    val tint = palette[(label.hashCode() and 0x7fffffff) % palette.size]
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.72f))))
            .border(1.dp, Color.White.copy(alpha = 0.2f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

@Composable
private fun AaSessionCard(
    session: AapSession,
    onClick: () -> Unit,
) {
    val c = LocalAaColors.current
    val agentName = session.agent.title?.takeIf { it.isNotBlank() } ?: session.agent.id
    val cwd = session.cwd?.takeIf { it.isNotBlank() }
    val pending = session.pendingInteractionCount ?: 0

    AaCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        padding = PaddingValues(15.dp),
        onClick = onClick,
        highlight = session.isUnread,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            AaAgentAvatar(label = agentName)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (session.isUnread) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(c.accent),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = session.title.ifBlank { session.id },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (session.isPinned) {
                        Spacer(Modifier.width(8.dp))
                        AaPill(
                            text = "置顶",
                            container = c.accentSoft,
                            contentColor = c.accentText,
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AaPill(
                        text = agentName,
                        container = c.surfaceMuted,
                        contentColor = c.textSecondary,
                        icon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.widthIn(max = 150.dp),
                    )
                    AaStatusPill(session.status)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatAaTime(session.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                        maxLines = 1,
                    )
                }
                if (cwd != null) {
                    Spacer(Modifier.height(9.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = c.textTertiary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = cwd,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (pending > 0) {
                    Spacer(Modifier.height(10.dp))
                    AaPill(
                        text = "等待审批 $pending 项",
                        container = c.amberSoft,
                        contentColor = c.amberText,
                        icon = Icons.Rounded.HourglassEmpty,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(20.dp),
            )
        }
    }
}

@Composable
private fun AaConversationScreen(
    state: AgentsAnywhereUiState,
    conversation: AaConversationUi,
    viewModel: AgentsAnywhereViewModel,
) {
    val c = LocalAaColors.current
    val session = conversation.session
    val uriHandler = LocalUriHandler.current
    val listState = rememberLazyListState()
    val itemsCount = conversation.turns.sumOf { it.items.size }
    val status = session?.status
    val statusDot = when (status) {
        "running", "in_progress" -> c.green
        "waiting_interaction", "pending" -> c.amber
        "error", "failed" -> c.red
        else -> c.textTertiary
    }
    val agentName = session?.agent?.let { it.title?.takeIf { t -> t.isNotBlank() } ?: it.id }.orEmpty()
    val subtitle = listOfNotNull(
        agentName.takeIf { it.isNotBlank() },
        status?.let { statusLabel(it) },
    ).joinToString(" · ").ifBlank { null }

    LaunchedEffect(
        itemsCount,
        conversation.turns.lastOrNull()?.items?.lastOrNull()?.id,
        conversation.turns.lastOrNull()?.status,
        conversation.running,
    ) {
        val lastIndex = itemsCount - 1
        if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex + if (conversation.running) 1 else 0)
        }
    }
    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            delay(3_500)
            viewModel.dismissNotice()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AaTopBar(
            title = session?.title?.ifBlank { "会话" } ?: "会话",
            subtitle = subtitle,
            subtitleDotColor = if (status != null) statusDot else null,
            onBack = viewModel::closeSession,
            actions = {
                if (conversation.running) {
                    AaIconActionButton(
                        icon = Icons.Rounded.StopCircle,
                        contentDescription = "中断运行",
                        onClick = viewModel::interruptSession,
                        tint = c.red,
                    )
                }
            },
        )
        AaNoticeBanner(state.notice, viewModel::dismissNotice)

        val topError = conversation.error ?: conversation.loadError
        if (topError != null) {
            AaErrorBanner(
                message = topError,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                onRetry = viewModel::retryConversation,
            )
        }
        if (conversation.loadState == "loading") {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = c.accent,
                trackColor = Color.Transparent,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                conversation.turns.isEmpty() && conversation.loadState == "loading" -> {
                    AaLoadingState(
                        text = "正在加载会话…",
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                conversation.turns.isEmpty() && conversation.loadState == "failed" -> {
                    AaErrorState(
                        message = conversation.loadError ?: "无法加载会话历史",
                        onRetry = viewModel::retryConversation,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                conversation.turns.isEmpty() -> {
                    AaEmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "开始对话",
                        message = "发送第一条指令，Agent 会在这里回复。",
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        conversation.turns.forEach { turn ->
                            items(turn.items, key = { it.id }) { item ->
                                AaTimelineItemRow(item)
                            }
                        }
                        if (conversation.running) {
                            item(key = "running-indicator") {
                                Row(
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.6.dp,
                                        color = c.accent,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Agent 正在处理…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (conversation.queued.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                AaPill(
                    text = "队列中有 ${conversation.queued.size} 条待发消息",
                    container = c.surfaceMuted,
                    contentColor = c.textSecondary,
                    dotColor = c.accent,
                )
            }
        }

        val activeInteractions = conversation.interactions.sortedByDescending { it.blocking }
        if (activeInteractions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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

@Composable
private fun AaTimelineItemRow(item: AaTimelineItemUi) {
    val c = LocalAaColors.current
    when {
        item.type == "user" -> {
            val text = item.parts.joinToString("\n") { it.displayText() }.ifBlank {
                item.text.orEmpty()
            }
            if (text.isBlank()) return
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                val shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 6.dp,
                )
                Box(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(c.gradStart, c.gradEnd)))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onGradient,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        )
                    }
                }
            }
        }
        item.type == "message" -> {
            val shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(c.surfaceElevated, c.surface)))
                    .border(1.dp, c.border, shape)
                    .padding(horizontal = 15.dp, vertical = 12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.parts.isEmpty()) {
                        val text = item.text.orEmpty()
                        if (text.isNotBlank()) {
                            SelectionContainer {
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textPrimary,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                )
                            }
                        }
                    } else {
                        item.parts.forEach { part -> AaMessagePart(part) }
                    }
                }
            }
        }
        item.type == "thinking" -> {
            val text = item.text?.trim()?.takeIf { it.isNotBlank() } ?: return
            var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
            val shape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .clip(shape)
                    .background(c.surfaceElevated.copy(alpha = if (c.dark) 0.56f else 0.72f))
                    .border(1.dp, c.border, shape)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = c.textTertiary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "思考过程",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = c.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (expanded) "收起" else "展开",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accentText,
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = c.accentText,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (expanded) {
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                    }
                }
            }
        }
        item.type == "tool" -> {
            var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
            val tint = when (item.status) {
                "completed" -> c.green
                "failed" -> c.red
                "in_progress", "pending" -> c.amber
                else -> c.textSecondary
            }
            val body = item.output?.trim()?.takeIf { it.isNotBlank() }
                ?: item.input?.trim()?.takeIf { it.isNotBlank() }
            val isLong = body != null && (body.length > 320 || body.lineSequence().count() > 6)

            AaCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                padding = PaddingValues(13.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AaIconTile(
                        icon = Icons.Rounded.Terminal,
                        tint = tint,
                        container = tint.copy(alpha = 0.14f),
                        size = 36.dp,
                        corner = 12.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.title?.takeIf { it.isNotBlank() } ?: "工具调用",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        item.kind?.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (item.status != null) {
                        Spacer(Modifier.width(8.dp))
                        AaToolStatusPill(item.status)
                    }
                }
                if (body != null) {
                    Spacer(Modifier.height(10.dp))
                    val bodyShape = RoundedCornerShape(13.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(bodyShape)
                            .background(c.surfaceMuted)
                            .border(1.dp, c.border, bodyShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        SelectionContainer {
                            Text(
                                text = body,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = if (item.status == "failed") c.redText else c.textSecondary,
                                ),
                                maxLines = if (expanded) Int.MAX_VALUE else 7,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isLong) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (expanded) "收起" else "展开全部",
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { expanded = !expanded }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = c.accentText,
                            )
                        }
                    }
                }
            }
        }
        item.type == "slot_ref" -> {
            AaCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "子任务 · ${item.title.orEmpty().ifBlank { item.slotId ?: "引用" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        item.type == "notice" -> {
            val text = listOfNotNull(
                item.title?.takeIf { it.isNotBlank() } ?: item.kind?.takeIf { it.isNotBlank() },
                item.detail?.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "提示" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                AaPill(
                    text = text,
                    container = c.surfaceMuted,
                    contentColor = c.textSecondary,
                    icon = Icons.Rounded.Info,
                )
            }
        }
        else -> {
            val fallback = item.title ?: item.text
            if (!fallback.isNullOrBlank()) {
                Text(
                    text = fallback,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AaMessagePart(part: AapContentPart) {
    val c = LocalAaColors.current
    when (part.type) {
        "file_ref" -> {
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(c.surfaceMuted)
                    .border(1.dp, c.border, shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = part.label?.takeIf { it.isNotBlank() } ?: part.path ?: "文件",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    part.lineRangeText()?.let {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = c.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        "attachment" -> {
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(c.surfaceMuted)
                    .border(1.dp, c.border, shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AttachFile,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = part.name?.takeIf { it.isNotBlank() } ?: part.path ?: "附件",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        "snippet" -> {
            val text = part.text.orEmpty()
            if (text.isNotBlank()) {
                val shape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(c.surfaceMuted)
                        .border(1.dp, c.border, shape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = c.textSecondary,
                            ),
                        )
                    }
                }
            }
        }
        else -> {
            val text = part.text.orEmpty()
            if (text.isNotBlank()) {
                SelectionContainer {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    )
                }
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
    val c = LocalAaColors.current
    var pendingConfirm by remember(interaction.id) { mutableStateOf<AapInteractionAction?>(null) }

    AaCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        padding = PaddingValues(15.dp),
        highlight = interaction.blocking,
        highlightColor = if (interaction.blocking) c.amber else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AaIconTile(
                icon = if (interaction.blocking) Icons.Rounded.Shield else Icons.Rounded.Info,
                tint = if (interaction.blocking) c.amber else c.accent,
                container = if (interaction.blocking) c.amberSoft else c.accentSoft,
                size = 38.dp,
                corner = 13.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = interaction.title.ifBlank { interaction.role },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                interaction.badge?.label?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (interaction.blocking) c.amberText else c.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (interaction.blocking) {
                Spacer(Modifier.width(8.dp))
                AaPill(
                    text = "等待处理",
                    container = c.amberSoft,
                    contentColor = c.amberText,
                    dotColor = c.amber,
                )
            }
        }
        interaction.summary?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                lineHeight = 19.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (interaction.metrics?.isNotEmpty() == true) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = interaction.metrics.joinToString(" · ") { "${it.label} ${it.value}" },
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
        }
        if (interaction.actions.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                interaction.actions.forEach { action ->
                    when (action.kind) {
                        "button" -> {
                            val danger = action.tone == "danger" || action.tone == "warning"
                            AaSoftButton(
                                text = action.label.ifBlank { action.id },
                                onClick = {
                                    if (action.confirm != null) pendingConfirm = action
                                    else onRespond(action.id, null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (danger) c.redSoft else c.accentSoft,
                                contentColor = if (danger) c.redText else c.accentText,
                                borderColor = if (danger) c.red.copy(alpha = 0.26f) else c.accent.copy(alpha = 0.26f),
                            )
                        }
                        "text_input" -> AaTextInputAction(action = action, onRespond = onRespond)
                        "open_url" -> {
                            action.url?.takeIf { it.isNotBlank() }?.let { url ->
                                AaSoftButton(
                                    text = action.label.ifBlank { "打开授权页面" },
                                    icon = Icons.Rounded.OpenInNew,
                                    onClick = { onOpenUrl(url) },
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = c.accentSoft,
                                    contentColor = c.accentText,
                                    borderColor = c.accent.copy(alpha = 0.26f),
                                )
                            }
                        }
                        "form" -> AaFormAction(action = action, onRespond = onRespond)
                    }
                }
            }
        }
    }

    pendingConfirm?.let { action ->
        val danger = action.tone == "danger" || action.tone == "warning"
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = action.label.ifBlank { "确认操作" },
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                )
            },
            text = {
                Text(
                    text = action.confirm.orEmpty(),
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingConfirm = null
                        onRespond(action.id, null)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (danger) c.redText else c.accentText,
                    ),
                ) {
                    Text("确认", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingConfirm = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.textSecondary),
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun AaTextInputAction(
    action: AapInteractionAction,
    onRespond: (String, JsonElement?) -> Unit,
) {
    val c = LocalAaColors.current
    var value by remember(action.id) { mutableStateOf(action.initialValue.orEmpty()) }
    val multiline = action.multiline == true
    Column(modifier = Modifier.fillMaxWidth()) {
        AaTextField(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier.fillMaxWidth(),
            label = action.label.ifBlank { "输入反馈" },
            placeholder = action.placeholder,
            singleLine = !multiline,
            minLines = if (multiline) 2 else 1,
            maxLines = if (multiline) 4 else 1,
        )
        Spacer(Modifier.height(8.dp))
        AaGradientButton(
            text = action.submitLabel?.ifBlank { action.label } ?: "提交",
            enabled = value.isNotBlank(),
            onClick = { onRespond(action.id, JsonPrimitive(value)) },
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
        )
    }
}

@Composable
private fun AaFormAction(
    action: AapInteractionAction,
    onRespond: (String, JsonElement?) -> Unit,
) {
    val c = LocalAaColors.current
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        action.label.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = c.textSecondary,
            )
        }
        fields.forEach { field ->
            when (field.input.type) {
                "single_select", "multi_select" -> {
                    val multi = field.input.type == "multi_select"
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = field.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary,
                        )
                        field.input.options.orEmpty().forEach { option ->
                            val selected = if (multi) {
                                multiValues[field.id]?.contains(option.value) == true
                            } else {
                                selections[field.id] == option.value
                            }
                            AaOptionRow(
                                text = option.label.ifBlank { option.value },
                                selected = selected,
                                multi = multi,
                                onClick = {
                                    if (multi) {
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
                            )
                        }
                    }
                }
                else -> {
                    val secret = field.input.secret == true
                    AaTextField(
                        value = textValues[field.id].orEmpty(),
                        onValueChange = { textValues[field.id] = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = field.label,
                        placeholder = field.input.placeholder,
                        visualTransformation = if (secret) {
                            PasswordVisualTransformation()
                        } else {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        },
                        singleLine = true,
                    )
                }
            }
        }
        AaGradientButton(
            text = action.submitLabel?.ifBlank { "提交" } ?: "提交",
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
            height = 46.dp,
        )
    }
}

@Composable
private fun AaOptionRow(
    text: String,
    selected: Boolean,
    multi: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalAaColors.current
    val shape = RoundedCornerShape(12.dp)
    val boxShape = if (multi) RoundedCornerShape(5.dp) else CircleShape
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) c.accentSoft else c.surfaceMuted)
            .border(
                width = 1.dp,
                color = if (selected) c.accent.copy(alpha = 0.5f) else c.border,
                shape = shape,
            )
            .clickable(role = if (multi) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(boxShape)
                .background(if (selected) c.accent else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (selected) c.accent else c.borderStrong,
                    shape = boxShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = c.onGradient,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) c.accentText else c.textPrimary,
        )
    }
}

@Composable
private fun AaComposer(
    sessionId: String,
    enabled: Boolean,
    sending: Boolean,
    onSend: (String, () -> Unit) -> Unit,
) {
    val c = LocalAaColors.current
    var draft by rememberSaveable(sessionId) { mutableStateOf("") }
    val canSend = enabled && draft.isNotBlank()
    val shape = CircleShape
    val sendShadow = if (canSend) {
        Modifier.shadow(
            elevation = 8.dp,
            shape = shape,
            ambientColor = c.gradStart.copy(alpha = 0.35f),
            spotColor = c.gradEnd.copy(alpha = 0.25f),
        )
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val fieldShape = RoundedCornerShape(26.dp)
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(fieldShape)
                .background(c.surfaceElevated)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(c.borderStrong, c.border)),
                    shape = fieldShape,
                )
                .padding(horizontal = 16.dp, vertical = 13.dp),
        ) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                enabled = enabled,
                maxLines = 5,
                textStyle = TextStyle(
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Normal,
                ),
                cursorBrush = SolidColor(c.accent),
                decorationBox = { inner ->
                    Box {
                        if (draft.isEmpty()) {
                            Text(
                                text = "发送消息给 Agent…",
                                color = c.textTertiary,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                            )
                        }
                        inner()
                    }
                },
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .then(sendShadow)
                .clip(shape)
                .background(
                    if (canSend) {
                        Brush.linearGradient(listOf(c.gradStart, c.gradEnd))
                    } else {
                        SolidColor(c.surfaceMuted)
                    },
                )
                .border(
                    width = 1.dp,
                    color = if (canSend) Color.White.copy(alpha = 0.18f) else c.border,
                    shape = shape,
                )
                .clickable(enabled = canSend, role = Role.Button) {
                    val text = draft
                    onSend(text) { draft = "" }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (sending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = c.accent,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "发送",
                    tint = if (canSend) c.onGradient else c.textTertiary,
                    modifier = Modifier.size(22.dp),
                )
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
    val c = LocalAaColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom))),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AaIconActionButton(
                icon = Icons.Rounded.Close,
                contentDescription = "取消配对",
                onClick = onCancel,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "端到端加密配对",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                AaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    shape = RoundedCornerShape(28.dp),
                    padding = PaddingValues(24.dp),
                ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AaBrandMark(size = 64.dp, icon = Icons.Rounded.Lock)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = pairing.deviceName.ifBlank { "设备" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))

                    when (pairing.phase) {
                        "starting", "waiting_host" -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(34.dp),
                                strokeWidth = 3.dp,
                                color = c.accent,
                            )
                            Spacer(Modifier.height(16.dp))
                            AaPill(
                                text = "等待设备允许",
                                container = c.amberSoft,
                                contentColor = c.amberText,
                                dotColor = c.amber,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (pairing.phase == "starting") {
                                    "正在向设备发起配对请求…"
                                } else {
                                    "请在设备屏幕上允许本次配对请求。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp,
                            )
                            Spacer(Modifier.height(20.dp))
                            AaSoftButton(
                                text = "取消配对",
                                onClick = onCancel,
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = c.surfaceMuted,
                                contentColor = c.textSecondary,
                                borderColor = c.border,
                            )
                        }
                        "confirm_code" -> {
                            Text(
                                text = "核对 8 位配对码",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "确认这台设备与 ${pairing.deviceName.ifBlank { "目标设备" }} 屏幕上显示的配对码一致。",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp,
                            )
                            Spacer(Modifier.height(16.dp))
                            val codeShape = RoundedCornerShape(20.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(codeShape)
                                    .background(c.surfaceMuted)
                                    .border(1.dp, c.borderStrong, codeShape)
                                    .padding(horizontal = 10.dp, vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = formatSasCode(pairing.sasCode.orEmpty()),
                                        style = TextStyle(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 30.sp,
                                            letterSpacing = 3.sp,
                                            color = c.textPrimary,
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            pairing.fingerprint?.takeIf { it.isNotBlank() }?.let { fingerprint ->
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "设备公钥指纹",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textTertiary,
                                    letterSpacing = 0.8.sp,
                                )
                                Spacer(Modifier.height(5.dp))
                                val fpShape = RoundedCornerShape(12.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(fpShape)
                                        .background(c.surfaceMuted)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = fingerprint,
                                            style = TextStyle(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                                color = c.textSecondary,
                                            ),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            AaGradientButton(
                                text = "确认一致并继续",
                                icon = Icons.Rounded.CheckCircle,
                                onClick = onConfirm,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            TextButton(onClick = onCancel) {
                                Text("取消配对", color = c.textSecondary)
                            }
                        }
                        "confirming" -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(34.dp),
                                strokeWidth = 3.dp,
                                color = c.accent,
                            )
                            Spacer(Modifier.height(16.dp))
                            AaPill(
                                text = "正在验证",
                                container = c.accentSoft,
                                contentColor = c.accentText,
                                dotColor = c.accent,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "等待设备端确认，并验证端到端加密连接…",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp,
                            )
                        }
                        else -> {
                            AaIconTile(
                                icon = Icons.Rounded.ErrorOutline,
                                tint = c.red,
                                container = c.redSoft,
                                size = 56.dp,
                                corner = 18.dp,
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "配对未完成",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.textPrimary,
                            )
                            Spacer(Modifier.height(10.dp))
                            AaErrorBanner(
                                message = pairing.error ?: "配对失败，请重试",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(18.dp))
                            AaGradientButton(
                                text = "重新发起配对",
                                icon = Icons.Rounded.Refresh,
                                onClick = onRetry,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            TextButton(onClick = onCancel) {
                                Text("关闭", color = c.textSecondary)
                            }
                        }
                    }
                }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = c.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "仅在设备屏幕显示相同配对码时继续",
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
        }
    }
}

private fun platformLabel(raw: String): String = when (raw.trim().lowercase()) {
    "macos", "darwin" -> "macOS"
    "windows" -> "Windows"
    "linux" -> "Linux"
    "android" -> "Android"
    "ios" -> "iOS"
    else -> raw.trim().ifBlank { "未知平台" }
}

private fun modeLabel(modeHint: String?): String =
    if (modeHint == "encrypted") "端到端加密" else "普通模式"

private fun formatSasCode(raw: String): String {
    val alnum = raw.filter { it.isLetterOrDigit() }.uppercase()
    return if (alnum.length > 4) alnum.chunked(4).joinToString("-") else raw.uppercase()
}

private fun formatAaTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "—"
    return runCatching {
        val instant = Instant.parse(raw)
        val seconds = Duration.between(instant, Instant.now()).seconds
        when {
            seconds in 0..59 -> "刚刚"
            seconds in 60..3_599 -> "${seconds / 60} 分钟前"
            seconds in 3_600..86_399 -> "${seconds / 3_600} 小时前"
            seconds in 86_400..2_591_999 -> "${seconds / 86_400} 天前"
            else -> DateTimeFormatter.ofPattern("MM-dd HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(instant)
        }
    }.getOrDefault(raw)
}

private fun AapContentPart.displayText(): String = when (type) {
    "text", "snippet" -> text.orEmpty()
    "file_ref" -> buildString {
        append("文件 ")
        append(label?.takeIf { it.isNotBlank() } ?: path.orEmpty())
        lineRangeText()?.let { append(" ").append(it) }
    }
    "attachment" -> "附件 ${name?.takeIf { it.isNotBlank() } ?: path.orEmpty()}"
    else -> text ?: path ?: name ?: ""
}

private fun AapContentPart.lineRangeText(): String? {
    val start = startLine ?: return null
    val end = endLine
    return buildString {
        append(path?.takeIf { it.isNotBlank() } ?: label ?: "")
        append(":")
        append(start)
        if (end != null) append("-").append(end)
    }.takeIf { it.isNotBlank() }
}
