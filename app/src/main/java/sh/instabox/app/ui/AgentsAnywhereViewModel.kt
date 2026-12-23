package sh.instabox.app.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.agentsanywhere.v3.core.aap.AapContentPart
import dev.agentsanywhere.v3.core.aap.AapSelection
import dev.agentsanywhere.v3.core.aap.AapSelectionUpdate
import dev.agentsanywhere.v3.core.aap.AapSession
import dev.agentsanywhere.v3.core.aap.AapSessionsClient
import dev.agentsanywhere.v3.core.lan.LanConstants
import dev.agentsanywhere.v3.core.lan.LanCrypto
import dev.agentsanywhere.v3.core.lan.LanEndpoint
import dev.agentsanywhere.v3.core.lan.LanEndpointKind
import dev.agentsanywhere.v3.core.lan.LanEndpointProber
import dev.agentsanywhere.v3.core.lan.LanHelloPayload
import dev.agentsanywhere.v3.core.lan.LanHttpClient
import dev.agentsanywhere.v3.core.lan.LanPairingCoordinator
import dev.agentsanywhere.v3.core.lan.LanPairingPollOutcome
import dev.agentsanywhere.v3.core.lan.LanPairingStartOutcome
import dev.agentsanywhere.v3.core.lan.LanPeerRecord
import dev.agentsanywhere.v3.core.lan.LanPeerStore
import dev.agentsanywhere.v3.core.security.Base64Url
import dev.agentsanywhere.v3.core.security.ClientIdentityStore
import dev.agentsanywhere.v3.core.security.PairingErrorCode
import dev.agentsanywhere.v3.core.security.PairingException
import io.github.t4wefan.meshcall.ErrorCode
import io.github.t4wefan.meshcall.E2EIdentity
import io.github.t4wefan.meshcall.Mesh
import io.github.t4wefan.meshcall.MeshCallException
import io.github.t4wefan.meshcall.MeshOptions
import io.github.t4wefan.meshcall.Router
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import sh.instabox.app.data.AgentsAnywhereSecureStore
import sh.instabox.app.data.InstaboxApi
import sh.instabox.app.data.KeyStore
import sh.instabox.app.data.Machine
import java.io.IOException
import java.time.Instant
import java.util.UUID

@Immutable
data class AaPairingUi(
    val deviceId: String,
    val deviceName: String,
    val phase: String, // starting | waiting_host | confirm_code | confirming | failed
    val sasCode: String? = null,
    val fingerprint: String? = null,
    val error: String? = null,
)

@Immutable
data class AgentsAnywhereUiState(
    val endpointUrl: String = "",
    val connecting: Boolean = false,
    val connectionError: String? = null,
    val quickLoading: Boolean = false,
    val quickStep: String? = null,
    val quickError: String? = null,
    val quickMachines: List<Machine> = emptyList(),
    val peer: LanPeerRecord? = null,
    val hello: LanHelloPayload? = null,
    val sessions: List<AapSession> = emptyList(),
    val sessionsLoading: Boolean = false,
    val sessionsError: String? = null,
    val conversation: AaConversationUi? = null,
    val pairing: AaPairingUi? = null,
    val notice: String? = null,
)

/**
 * Direct Instabox -> Agents Anywhere Connector client.
 *
 * Reuses the AAP session protocol over a Noise_IK MeshCall tunnel opened directly against the
 * Instabox published port (`LanGateway`): `/lan/hello`, `/lan/pair/…`, `/lan/tunnel/open`,
 * `wss://<instabox-url>/mesh`. No Agents Anywhere account, control server, or cloud tunnel.
 */
class AgentsAnywhereViewModel(application: Application) : AndroidViewModel(application) {
    private val secureStore = AgentsAnywhereSecureStore(application)
    private val keyStore = KeyStore(application)
    private val instaboxApi = InstaboxApi()
    private val peerStore = LanPeerStore(secureStore)
    private val identity = ClientIdentityStore(secureStore)
    private val okHttp = LanHttpClient.defaultDirectOkHttpClient()
    private val meshOkHttp = LanHttpClient.defaultDirectMeshOkHttpClient()
    private val lanHttp = LanHttpClient(okHttp)

    private val _ui = MutableStateFlow(AgentsAnywhereUiState(endpointUrl = secureStore.get(KEY_ENDPOINT).orEmpty()))
    val ui: StateFlow<AgentsAnywhereUiState> = _ui.asStateFlow()

    private var connectJob: Job? = null
    private var quickJob: Job? = null
    private var sessionsJob: Job? = null
    private var conversationJob: Job? = null
    private var pairingCoordinator: LanPairingCoordinator? = null

    private var activeSessionId: String? = null
    private var activeDeviceId: String? = null
    private var conversationReducer: AaConversationReducer? = null
    private var tunnel: DeviceTunnel? = null
    private var lastEndpointUrl: String = ""
    private var lastPairingUri: String? = null

    init {
        val savedUrl = secureStore.get(KEY_ENDPOINT)
        val savedPeer = peerStore.all().firstOrNull()
        if (!savedUrl.isNullOrBlank() && savedPeer != null) {
            _ui.update { it.copy(endpointUrl = savedUrl, peer = savedPeer) }
            refreshSessions()
        }
    }

    fun dismissNotice() {
        _ui.update { it.copy(notice = null) }
    }

    fun startQuickConnect() {
        quickJob?.cancel()
        quickJob = viewModelScope.launch {
            try {
                val key = keyStore.apiKey
                    ?: throw IllegalStateException("请先在 Instabox 首页登录 API Key")
                _ui.update {
                    it.copy(
                        quickLoading = true,
                        quickStep = "正在获取 Instabox 机器列表…",
                        quickError = null,
                        quickMachines = emptyList(),
                        connectionError = null,
                    )
                }
                val machines = instaboxApi.machines(key)
                if (machines.isEmpty()) {
                    throw IllegalStateException("当前账号下没有 Instabox 机器")
                }
                val running = machines.filter { it.state == "running" }
                val target = when {
                    machines.size == 1 -> machines.first()
                    running.size == 1 -> running.first()
                    else -> null
                }
                if (target != null) {
                    runQuickConnect(key, target)
                    return@launch
                }
                _ui.update {
                    it.copy(
                        quickLoading = false,
                        quickStep = null,
                        quickError = null,
                        quickMachines = machines.sortedWith(
                            compareByDescending<Machine> { it.state == "running" }.thenBy { it.name },
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        quickLoading = false,
                        quickStep = null,
                        quickError = e.aaMessage(),
                    )
                }
            }
        }
    }

    fun quickConnectMachine(machine: Machine) {
        quickJob?.cancel()
        quickJob = viewModelScope.launch {
            try {
                val key = keyStore.apiKey
                    ?: throw IllegalStateException("请先在 Instabox 首页登录 API Key")
                runQuickConnect(key, machine)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        quickLoading = false,
                        quickStep = null,
                        quickError = e.aaMessage(),
                    )
                }
            }
        }
    }

    private suspend fun runQuickConnect(key: String, selected: Machine) {
        _ui.update {
            it.copy(
                quickLoading = true,
                quickStep = "正在准备机器 ${selected.name}…",
                quickError = null,
                quickMachines = emptyList(),
                connectionError = null,
            )
        }
        val machine = ensureMachineRunning(key, selected)
        _ui.update { it.copy(quickStep = "正在发布 17420 直连端口…") }
        val ports = instaboxApi.ports(key, machine.id)
        val existing = ports.ports.firstOrNull { it.port == QUICK_CONNECTOR_PORT }
        val url = when {
            existing == null -> instaboxApi.publishPort(
                key = key,
                machineId = machine.id,
                port = QUICK_CONNECTOR_PORT,
                name = "Agents Anywhere",
                access = "public",
            ).url
            existing.access == "public" -> existing.url
            else -> throw IllegalStateException(
                "17420 端口已作为私密端口发布，请先在机器详情页改为公开端口后再试",
            )
        }
        if (url.isBlank()) {
            throw IllegalStateException("Instabox 未返回 17420 端口的访问地址")
        }
        _ui.update { it.copy(quickStep = "正在启动 Agents Anywhere Connector…") }
        val result = instaboxApi.exec(
            key = key,
            machineId = machine.id,
            cmd = QUICK_CONNECT_SCRIPT,
            timeoutSeconds = 150,
        )
        if (result.exitCode != 0 || result.timedOut) {
            val detail = listOf(result.stderr, result.stdout)
                .filter { it.isNotBlank() }
                .joinToString("\n")
                .trim()
                .takeLast(400)
            val reason = if (result.timedOut) "远程命令超时" else "远程配置失败（退出码 ${result.exitCode}）"
            throw IllegalStateException(if (detail.isBlank()) reason else "$reason：$detail")
        }
        val pairingUri = result.stdout
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("aa-lan://") }
            ?: throw IllegalStateException(
                "未获取到配对链接：${listOf(result.stdout, result.stderr).joinToString(" ").trim().takeLast(300)}",
            )
        _ui.update { it.copy(quickLoading = false, quickStep = null, quickError = null) }
        connect(url, pairingUri)
    }

    private suspend fun ensureMachineRunning(key: String, selected: Machine): Machine {
        var current = runCatching { instaboxApi.machine(key, selected.id) }.getOrDefault(selected)
        if (current.state == "running") return current
        val transitional = current.state in TRANSITIONAL_MACHINE_STATES
        if (!transitional) {
            val action = when (current.state) {
                "suspended", "paused" -> "resume"
                else -> "start"
            }
            _ui.update { it.copy(quickStep = "正在启动机器 ${current.name}…") }
            instaboxApi.machineAction(key, current.id, action)
        }
        val deadline = System.currentTimeMillis() + 90_000L
        while (System.currentTimeMillis() < deadline) {
            delay(2_000L)
            current = instaboxApi.machine(key, current.id)
            if (current.state == "running") return current
            if (current.state == "failed" || current.state == "error") {
                throw IllegalStateException("机器启动失败：${current.lastError?.message ?: current.state}")
            }
        }
        throw IllegalStateException("机器 ${current.name} 启动超时，请稍后重试")
    }

    fun connect(endpointUrl: String, pairingUri: String? = null) {
        val raw = endpointUrl.trim()
        val endpoint = LanCrypto.parseEndpointString(
            raw = raw,
            defaultPort = LanConstants.DEFAULT_PORT,
            kind = LanEndpointKind.CUSTOM,
        )
        if (raw.isEmpty() || endpoint == null) {
            _ui.update {
                it.copy(
                    connecting = false,
                    connectionError = if (raw.isEmpty()) {
                        "请输入 Instabox 发布端口地址"
                    } else {
                        "服务地址无法识别，请输入类似 https://17420-xxx.instabox.tech 的地址"
                    },
                )
            }
            return
        }
        lastEndpointUrl = raw
        lastPairingUri = pairingUri?.trim()?.takeIf { it.isNotEmpty() }
        connectJob?.cancel()
        sessionsJob?.cancel()
        conversationJob?.cancel()
        closeTunnel()
        _ui.update {
            it.copy(
                connecting = true,
                connectionError = null,
                quickError = null,
                pairing = null,
                sessionsError = null,
            )
        }
        connectJob = viewModelScope.launch {
            try {
                val helloResult = lanHttp.hello(endpoint, timeoutMs = CONNECT_TIMEOUT_MS)
                val hello = helloResult.hello
                if (hello.protocolVersion != LanConstants.PROTOCOL_VERSION) {
                    throw IllegalStateException("不支持的直连协议版本：${hello.protocolVersion}")
                }
                if (!Base64Url.isValidKey32(hello.e2ePublicKey)) {
                    throw IllegalStateException("设备返回的端到端公钥无效")
                }

                val existing = peerStore.get(hello.deviceId)
                    ?.takeIf { it.e2ePublicKey == hello.e2ePublicKey }
                val record = if (existing != null) {
                    pinPeerRecord(existing, endpoint, hello)
                } else {
                    val uri = lastPairingUri
                        ?: throw IllegalStateException(
                            "首次连接需要粘贴配对链接。请在机器内运行 `anywhere-cli lan qr` 获取 aa-lan://v1?... 链接。",
                        )
                    val coordinator = LanPairingCoordinator(
                        httpClient = lanHttp,
                        prober = LanEndpointProber { ep, timeoutMs -> lanHttp.hello(ep, timeoutMs) },
                        identity = identity,
                        platform = "android",
                    )
                    pairingCoordinator = coordinator
                    when (
                        val outcome = coordinator.startPairing(
                            uri = uri,
                            endpoints = listOf(endpoint),
                            clientLabel = "InstaBox Android",
                            probeTimeoutMs = CONNECT_TIMEOUT_MS,
                        )
                    ) {
                        is LanPairingStartOutcome.ApprovedImmediately -> outcome.record
                        is LanPairingStartOutcome.AwaitingAllow -> pollLanPairing(
                            coordinator = coordinator,
                            outcome = outcome,
                            hello = hello,
                        )
                    }
                }

                peerStore.upsert(record)
                val origin = LanCrypto.formatHttpOrigin(endpoint)
                secureStore.put(KEY_ENDPOINT, origin)
                _ui.update {
                    it.copy(
                        endpointUrl = origin,
                        connecting = false,
                        connectionError = null,
                        peer = record,
                        hello = hello,
                        pairing = null,
                        sessionsError = null,
                    )
                }
                refreshSessions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val activePairing = _ui.value.pairing
                _ui.update {
                    it.copy(
                        connecting = false,
                        pairing = activePairing?.copy(phase = "failed", error = e.aaMessage()),
                        connectionError = if (activePairing == null) e.aaMessage() else null,
                    )
                }
            }
        }
    }

    private suspend fun pollLanPairing(
        coordinator: LanPairingCoordinator,
        outcome: LanPairingStartOutcome.AwaitingAllow,
        hello: LanHelloPayload,
    ): LanPeerRecord {
        val pairingId = outcome.pairingId
        val deviceName = hello.deviceName.trim().ifEmpty { hello.deviceId }
        _ui.update {
            it.copy(
                pairing = AaPairingUi(
                    deviceId = hello.deviceId,
                    deviceName = deviceName,
                    phase = "waiting_host",
                ),
            )
        }
        var attempts = 0
        while (viewModelScope.isActive && attempts < MAX_PAIRING_POLLS) {
            when (val poll = coordinator.poll(pairingId)) {
                is LanPairingPollOutcome.StillWaiting -> Unit
                is LanPairingPollOutcome.ChallengeReady -> {
                    _ui.update {
                        it.copy(
                            pairing = it.pairing?.copy(
                                phase = "confirm_code",
                                sasCode = poll.challenge.sasCode,
                                fingerprint = poll.challenge.fingerprint,
                                error = null,
                            ),
                        )
                    }
                }
                is LanPairingPollOutcome.Approved -> return poll.record
                is LanPairingPollOutcome.TerminalError -> {
                    coordinator.cancel(pairingId)
                    throw PairingException(poll.code, poll.message)
                }
            }
            delay(1_000)
            attempts += 1
        }
        coordinator.cancel(pairingId)
        throw PairingException(PairingErrorCode.PAIRING_EXPIRED, "等待设备授权超时，请重新生成配对链接。")
    }

    private fun pinPeerRecord(
        record: LanPeerRecord,
        endpoint: LanEndpoint,
        hello: LanHelloPayload? = null,
    ): LanPeerRecord {
        val pinned = endpoint.copy(kind = LanEndpointKind.CUSTOM.wire)
        return record.copy(
            name = hello?.deviceName?.trim()?.ifEmpty { record.name } ?: record.name,
            platform = hello?.platform?.trim()?.takeIf { it.isNotEmpty() } ?: record.platform,
            endpoints = listOf(pinned),
            lastGoodEndpoint = pinned.key,
            pinnedEndpoint = pinned.key,
            lastConnectedAt = Instant.now().toString(),
        )
    }

    fun startPairing() {
        val endpoint = lastEndpointUrl.ifBlank { _ui.value.endpointUrl }
        connect(endpoint, lastPairingUri)
    }

    fun confirmPairing() {
        _ui.update { it.copy(pairing = it.pairing?.copy(phase = "confirming")) }
    }

    fun cancelPairing() {
        connectJob?.cancel()
        pairingCoordinator = null
        _ui.update { it.copy(pairing = null, connecting = false) }
    }

    fun refreshSessions() {
        val peer = _ui.value.peer ?: return
        if (_ui.value.sessionsLoading) return
        sessionsJob?.cancel()
        _ui.update { it.copy(sessionsLoading = true, sessionsError = null) }
        sessionsJob = viewModelScope.launch {
            try {
                val sessions = withTunnel(peer.peerDeviceId) { rpc ->
                    AapSessionsClient(rpc, peer.peerDeviceId)
                        .getSessions(limit = 50, summaryOnly = false)
                        .sessions
                        .filter { !it.isHidden }
                        .sortedWith(
                            compareByDescending<AapSession> { it.isPinned }
                                .thenByDescending { it.updatedAt },
                        )
                }
                _ui.update { it.copy(sessions = sessions, sessionsLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        sessionsLoading = false,
                        sessionsError = e.aaMessage(),
                    )
                }
            }
        }
    }

    fun openSession(session: AapSession) {
        val deviceId = _ui.value.peer?.peerDeviceId ?: return
        conversationJob?.cancel()
        activeSessionId = session.id
        activeDeviceId = deviceId
        val reducer = AaConversationReducer(session)
        conversationReducer = reducer
        _ui.update { it.copy(conversation = reducer.toUi()) }
        startConversationWatch(deviceId, session.id)
    }

    fun closeSession() {
        conversationJob?.cancel()
        activeSessionId = null
        activeDeviceId = null
        conversationReducer = null
        _ui.update { it.copy(conversation = null) }
    }

    fun forgetConnection() {
        connectJob?.cancel()
        sessionsJob?.cancel()
        conversationJob?.cancel()
        closeTunnel()
        _ui.value.peer?.let { peerStore.remove(it.peerDeviceId) }
        secureStore.remove(KEY_ENDPOINT)
        activeSessionId = null
        activeDeviceId = null
        conversationReducer = null
        _ui.update { AgentsAnywhereUiState() }
    }

    fun sendMessage(text: String, onSuccess: () -> Unit = {}) {
        val deviceId = activeDeviceId ?: return
        val sessionId = activeSessionId ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (_ui.value.conversation?.sending == true) return
        _ui.update {
            it.copy(conversation = it.conversation?.copy(sending = true, error = null))
        }
        viewModelScope.launch {
            try {
                val clientMsgId = UUID.randomUUID().toString()
                withTunnel(deviceId) { rpc ->
                    AapSessionsClient(rpc, deviceId).send(
                        sessionId = sessionId,
                        parts = listOf(AapContentPart.text(trimmed)),
                        clientMsgId = clientMsgId,
                    )
                }
                if (activeSessionId == sessionId) {
                    _ui.update {
                        it.copy(conversation = it.conversation?.copy(sending = false, error = null))
                    }
                    onSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeSessionId == sessionId) {
                    _ui.update {
                        it.copy(
                            conversation = it.conversation?.copy(
                                sending = false,
                                error = e.aaMessage(),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun updateSelection(selectionId: String, update: AapSelectionUpdate) {
        val deviceId = activeDeviceId ?: return
        val sessionId = activeSessionId ?: return
        val reducer = conversationReducer ?: return
        val previous = _ui.value.conversation?.session?.selections
        if (previous != null) {
            val optimistic = previous.map { selection ->
                if (selection.id != selectionId) selection else applySelectionUpdate(selection, update)
            }
            reducer.updateSelections(optimistic)
            publishConversation(reducer, clearError = true)
        }
        viewModelScope.launch {
            try {
                val updated = withTunnel(deviceId) { rpc ->
                    AapSessionsClient(rpc, deviceId).setSelections(
                        sessionId = sessionId,
                        values = mapOf(selectionId to update),
                    )
                }
                if (activeSessionId == sessionId) {
                    reducer.updateSelections(updated)
                    publishConversation(reducer, clearError = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeSessionId == sessionId) {
                    if (previous != null) {
                        reducer.updateSelections(previous)
                    }
                    publishConversation(reducer, error = e.aaMessage())
                }
            }
        }
    }

    private fun applySelectionUpdate(
        selection: AapSelection,
        update: AapSelectionUpdate,
    ): AapSelection = when (update) {
        is AapSelectionUpdate.Text -> selection.copy(value = JsonPrimitive(update.value))
        is AapSelectionUpdate.Toggle -> selection.copy(value = JsonPrimitive(update.value))
        is AapSelectionUpdate.Multi -> selection.copy(values = update.values)
    }

    fun respondInteraction(interactionId: String, actionId: String, input: JsonElement? = null) {
        val deviceId = activeDeviceId ?: return
        val sessionId = activeSessionId ?: return
        viewModelScope.launch {
            try {
                withTunnel(deviceId, retry = false) { rpc ->
                    AapSessionsClient(rpc, deviceId).interact(
                        sessionId = sessionId,
                        interactionId = interactionId,
                        actionId = actionId,
                        input = input,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeSessionId == sessionId) {
                    _ui.update {
                        it.copy(conversation = it.conversation?.copy(error = e.aaMessage()))
                    }
                }
            }
        }
    }

    fun interruptSession() {
        val deviceId = activeDeviceId ?: return
        val sessionId = activeSessionId ?: return
        viewModelScope.launch {
            try {
                withTunnel(deviceId) { rpc ->
                    AapSessionsClient(rpc, deviceId).interrupt(sessionId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeSessionId == sessionId) {
                    _ui.update {
                        it.copy(conversation = it.conversation?.copy(error = e.aaMessage()))
                    }
                }
            }
        }
    }

    fun retryConversation() {
        val deviceId = activeDeviceId ?: return
        val sessionId = activeSessionId ?: return
        conversationJob?.cancel()
        _ui.update { it.copy(conversation = it.conversation?.copy(error = null)) }
        startConversationWatch(deviceId, sessionId)
    }

    override fun onCleared() {
        quickJob?.cancel()
        closeTunnel()
        super.onCleared()
    }

    private fun startConversationWatch(deviceId: String, sessionId: String) {
        conversationJob = viewModelScope.launch {
            var failures = 0
            while (isActive && activeSessionId == sessionId) {
                val reducer = conversationReducer ?: break
                try {
                    val t = ensureTunnel(deviceId)
                    AapSessionsClient(t.mesh, deviceId)
                        .watch(sessionId, maxTurns = 30)
                        .collect { envelope ->
                            if (activeSessionId != sessionId) return@collect
                            reducer.apply(envelope.raw)
                            failures = 0
                            publishConversation(reducer, clearError = true)
                            if (reducer.sessionDeleted) throw SessionGone()
                        }
                    if (!isActive || activeSessionId != sessionId) break
                    failures += 1
                    if (failures >= MAX_CONVERSATION_RETRIES) {
                        publishConversation(reducer, error = "连接已断开")
                        break
                    }
                    delay(1_000)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SessionGone) {
                    if (activeSessionId == sessionId) {
                        _ui.update {
                            it.copy(conversation = it.conversation?.copy(error = "会话已删除"))
                        }
                    }
                    break
                } catch (e: Exception) {
                    if (!isActive || activeSessionId != sessionId) break
                    invalidateTunnel(deviceId)
                    failures += 1
                    publishConversation(reducer, error = e.aaMessage())
                    if (failures >= MAX_CONVERSATION_RETRIES) break
                    delay(2_000)
                }
            }
        }
    }

    private fun publishConversation(
        reducer: AaConversationReducer,
        error: String? = null,
        clearError: Boolean = false,
    ) {
        val base = reducer.toUi()
        _ui.update { state ->
            val current = state.conversation ?: return@update state
            state.copy(
                conversation = base.copy(
                    sending = current.sending,
                    error = when {
                        clearError -> null
                        error != null -> error
                        else -> current.error
                    },
                ),
            )
        }
    }

    private suspend fun <T> withTunnel(
        deviceId: String,
        retry: Boolean = true,
        block: suspend (Mesh) -> T,
    ): T {
        var current = ensureTunnel(deviceId)
        try {
            return block(current.mesh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (shouldRetryWithFreshTunnel(e)) {
                invalidateTunnel(deviceId)
            } else {
                throw e
            }
            if (!retry) throw e
            current = ensureTunnel(deviceId)
            return block(current.mesh)
        }
    }

    private fun shouldRetryWithFreshTunnel(e: Exception): Boolean = when (e) {
        is MeshCallException -> e.retryable || e.code in RETRYABLE_TUNNEL_CODES
        is IOException -> true
        else -> false
    }

    private fun currentEndpoint(): LanEndpoint? = LanCrypto.parseEndpointString(
        raw = _ui.value.endpointUrl,
        defaultPort = LanConstants.DEFAULT_PORT,
        kind = LanEndpointKind.CUSTOM,
    )

    private suspend fun ensureTunnel(deviceId: String): DeviceTunnel {
        val existing = tunnel
        if (
            existing != null &&
            existing.deviceId == deviceId &&
            existing.expiresAtMs - System.currentTimeMillis() > TUNNEL_FRESH_MARGIN_MS
        ) {
            return existing
        }
        closeTunnel()
        val peer = _ui.value.peer ?: peerStore.get(deviceId)
            ?: throw IllegalStateException("设备尚未配对")
        val endpoint = currentEndpoint()
            ?: throw IllegalStateException("服务地址无效")
        val opened = lanHttp.openTunnel(
            endpoint = endpoint,
            deviceId = peer.peerDeviceId,
            peerPublicKey = peer.e2ePublicKey,
            clientPrivateKey = identity.privateKey(),
            clientPublicKey = identity.publicKey(),
            timeoutMs = 30_000L,
        )
        val mesh = Mesh(
            Router(opened.wsUrl),
            MeshOptions(
                tunnel = opened.response.credential,
                e2eKey = peer.e2ePublicKey,
                e2eIdentity = E2EIdentity(
                    privateKey = identity.privateKey(),
                    instanceId = peer.peerDeviceId,
                ),
                httpClient = meshOkHttp,
            ),
        )
        try {
            mesh.connect()
        } catch (e: Throwable) {
            runCatching { mesh.close() }
            throw e
        }
        val expiresAt = runCatching { Instant.parse(opened.response.expiresAt).toEpochMilli() }
            .getOrDefault(System.currentTimeMillis() + 3_600_000L)
        return DeviceTunnel(deviceId, mesh, expiresAt).also { tunnel = it }
    }

    private fun invalidateTunnel(deviceId: String) {
        val current = tunnel ?: return
        if (current.deviceId == deviceId) {
            closeTunnel()
        }
    }

    private fun closeTunnel() {
        tunnel?.let { current ->
            runCatching { current.mesh.close() }
        }
        tunnel = null
    }

    private fun Throwable.aaMessage(): String = when (this) {
        is PairingException -> message
        is MeshCallException -> message?.takeIf { it.isNotBlank() } ?: code
        else -> message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName
    }

    private class DeviceTunnel(
        val deviceId: String,
        val mesh: Mesh,
        val expiresAtMs: Long,
    )

    private class SessionGone : Exception()

    private companion object {
        const val KEY_ENDPOINT = "instabox.aa.direct_endpoint"
        const val CONNECT_TIMEOUT_MS = 60_000L
        const val MAX_PAIRING_POLLS = 300
        const val MAX_CONVERSATION_RETRIES = 3
        const val TUNNEL_FRESH_MARGIN_MS = 60_000L
        const val QUICK_CONNECTOR_PORT = 17420
        val TRANSITIONAL_MACHINE_STATES = setOf(
            "creating",
            "starting",
            "stopping",
            "suspending",
            "resuming",
        )
        const val QUICK_CONNECT_SCRIPT = """
set -e
export PATH="/opt/npm/bin:${'$'}HOME/.npm-global/bin:${'$'}HOME/.local/bin:/usr/local/bin:/usr/bin:/bin:${'$'}PATH"
if ! command -v anywhere-cli >/dev/null 2>&1; then
  if command -v npm >/dev/null 2>&1; then
    npm install -g anywhere-cli@beta >/tmp/aa-setup.log 2>&1 || true
  fi
fi
if ! command -v anywhere-cli >/dev/null 2>&1; then
  echo "anywhere-cli 未安装且 npm 安装失败" >&2
  exit 127
fi
if ! anywhere-cli status >/dev/null 2>&1; then
  nohup anywhere-cli serve >/tmp/aa-serve.log 2>&1 &
  i=0
  while [ ${'$'}i -lt 30 ]; do
    anywhere-cli status >/dev/null 2>&1 && break
    i=${'$'}((i+1))
    sleep 1
  done
fi
anywhere-cli lan enable --port 17420 >/dev/null 2>&1 || true
anywhere-cli lan qr --ttl 600 2>/dev/null | grep -o 'aa-lan://[^ ]*' | head -n 1
"""

        val RETRYABLE_TUNNEL_CODES = setOf(
            ErrorCode.UNAUTHENTICATED,
            ErrorCode.UNAVAILABLE,
            ErrorCode.DEADLINE_EXCEEDED,
        )
    }
}
