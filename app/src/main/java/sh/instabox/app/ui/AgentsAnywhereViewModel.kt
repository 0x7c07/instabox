package sh.instabox.app.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.agentsanywhere.v3.core.AppChannelConfig
import dev.agentsanywhere.v3.core.aap.AapContentPart
import dev.agentsanywhere.v3.core.aap.AapSession
import dev.agentsanywhere.v3.core.aap.AapSessionsClient
import dev.agentsanywhere.v3.core.auth.AuthSession
import dev.agentsanywhere.v3.core.auth.AuthState
import dev.agentsanywhere.v3.core.auth.ControlHttpClient
import dev.agentsanywhere.v3.core.auth.ControlHttpException
import dev.agentsanywhere.v3.core.auth.DeviceFlowPollOutcome
import dev.agentsanywhere.v3.core.generated.ListDevicesResponseDeviceRecord
import dev.agentsanywhere.v3.core.mesh.ControlPlaneClient
import dev.agentsanywhere.v3.core.security.ClientIdentityStore
import dev.agentsanywhere.v3.core.security.PairingErrorCode
import dev.agentsanywhere.v3.core.security.PairingException
import dev.agentsanywhere.v3.core.security.SasPairingChallenge
import dev.agentsanywhere.v3.core.security.SasPairingCoordinator
import dev.agentsanywhere.v3.core.security.TrustStore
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
import okhttp3.OkHttpClient
import sh.instabox.app.data.AgentsAnywhereSecureStore
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

@Immutable
data class AaDeviceFlowUi(
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val expiresInSeconds: Int,
)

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
    val auth: AuthState = AuthState.SignedOut,
    val signingIn: Boolean = false,
    val loginError: String? = null,
    val deviceFlow: AaDeviceFlowUi? = null,
    val devices: List<ListDevicesResponseDeviceRecord> = emptyList(),
    val devicesLoading: Boolean = false,
    val devicesError: String? = null,
    val selectedDeviceId: String? = null,
    val sessions: List<AapSession> = emptyList(),
    val sessionsLoading: Boolean = false,
    val sessionsError: String? = null,
    val conversation: AaConversationUi? = null,
    val pairing: AaPairingUi? = null,
    val notice: String? = null,
)

/**
 * Native Agents Anywhere client state, built on the official Android client's core SDK:
 * AuthSession (OIDC/device-flow/local login), ControlPlaneClient (MeshCall control plane),
 * AAP sessions over device tunnels (including SAS-paired E2EE).
 */
class AgentsAnywhereViewModel(application: Application) : AndroidViewModel(application) {
    private val secureStore = AgentsAnywhereSecureStore(application)
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    private val auth = AuthSession(
        secureStore = secureStore,
        httpClientFactory = { url -> ControlHttpClient(url, okHttp) },
    )
    private val identityStore = ClientIdentityStore(secureStore)

    private val _ui = MutableStateFlow(AgentsAnywhereUiState(auth = auth.state.value))
    val ui: StateFlow<AgentsAnywhereUiState> = _ui.asStateFlow()

    private var control: ControlPlaneClient? = null
    private var coordinator: SasPairingCoordinator? = null
    private var trustStore: TrustStore? = null
    private var activeAccountKey: String? = null
    private var tunnel: DeviceTunnel? = null

    private var devicesJob: Job? = null
    private var sessionsJob: Job? = null
    private var conversationJob: Job? = null
    private var pairingJob: Job? = null
    private var deviceFlowJob: Job? = null
    private var loginJob: Job? = null

    private var activeSessionId: String? = null
    private var activeDeviceId: String? = null
    private var conversationReducer: AaConversationReducer? = null
    private var pendingPairingChallenge: SasPairingChallenge? = null

    init {
        viewModelScope.launch {
            auth.state.collect { state ->
                _ui.update { it.copy(auth = state) }
                if (state is AuthState.SignedOut) {
                    deviceFlowJob?.cancel()
                    loginJob?.cancel()
                    resetAccountState()
                    _ui.update {
                        it.copy(
                            signingIn = false,
                            loginError = null,
                            deviceFlow = null,
                        )
                    }
                } else {
                    val key = auth.accountScopeKey()
                    if (key != activeAccountKey) {
                        resetAccountState()
                        ensureAccount()
                        _ui.update {
                            it.copy(
                                signingIn = false,
                                loginError = null,
                                deviceFlow = null,
                            )
                        }
                        loadDevices()
                    }
                }
            }
        }
    }

    fun clearLoginError() {
        _ui.update { it.copy(loginError = null) }
    }

    fun dismissNotice() {
        _ui.update { it.copy(notice = null) }
    }

    fun startDeviceFlow(serverUrl: String = AppChannelConfig.current.defaultServerUrl) {
        if (_ui.value.signingIn) return
        val normalized = normalizeServerUrl(serverUrl) ?: return
        deviceFlowJob?.cancel()
        _ui.update { it.copy(signingIn = true, loginError = null, deviceFlow = null) }
        deviceFlowJob = viewModelScope.launch {
            try {
                val started = auth.startDeviceFlow(normalized, clientName = "InstaBox Android")
                _ui.update {
                    it.copy(
                        signingIn = false,
                        deviceFlow = AaDeviceFlowUi(
                            userCode = started.userCode,
                            verificationUri = started.verificationUri,
                            verificationUriComplete = started.verificationUriComplete
                                .ifBlank { started.verificationUri },
                            expiresInSeconds = started.expiresIn,
                        ),
                    )
                }
                var interval = started.interval.coerceAtLeast(1)
                while (isActive) {
                    delay(interval * 1_000L)
                    when (val outcome = auth.pollDeviceFlow(normalized, started.deviceCode)) {
                        is DeviceFlowPollOutcome.Pending -> {
                            interval = outcome.intervalSeconds.coerceAtLeast(1)
                        }
                        is DeviceFlowPollOutcome.Approved -> {
                            _ui.update { it.copy(deviceFlow = null, signingIn = false) }
                            break
                        }
                        DeviceFlowPollOutcome.Denied -> {
                            _ui.update {
                                it.copy(
                                    deviceFlow = null,
                                    signingIn = false,
                                    loginError = "登录请求已被拒绝",
                                )
                            }
                            break
                        }
                        DeviceFlowPollOutcome.Expired -> {
                            _ui.update {
                                it.copy(
                                    deviceFlow = null,
                                    signingIn = false,
                                    loginError = "设备码已过期，请重新获取",
                                )
                            }
                            break
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        signingIn = false,
                        deviceFlow = null,
                        loginError = e.aaMessage(),
                    )
                }
            }
        }
    }

    fun cancelDeviceFlow() {
        deviceFlowJob?.cancel()
        _ui.update { it.copy(deviceFlow = null, signingIn = false) }
    }

    fun signInWithPassword(serverUrl: String, email: String, password: String) {
        if (_ui.value.signingIn) return
        val normalized = normalizeServerUrl(serverUrl) ?: return
        if (email.isBlank() || password.isEmpty()) {
            _ui.update { it.copy(loginError = "请输入邮箱和密码") }
            return
        }
        _ui.update { it.copy(signingIn = true, loginError = null) }
        loginJob = viewModelScope.launch {
            try {
                auth.signInLocal(normalized, email.trim(), password)
                _ui.update { it.copy(signingIn = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(signingIn = false, loginError = e.aaMessage()) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            runCatching { auth.signOut() }
        }
    }

    fun loadDevices() {
        val c = ensureAccountOrNull() ?: return
        if (_ui.value.devicesLoading) return
        _ui.update { it.copy(devicesLoading = true, devicesError = null) }
        devicesJob = viewModelScope.launch {
            try {
                val devices = c.listDevices()
                _ui.update { it.copy(devices = devices, devicesLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(devicesLoading = false, devicesError = e.aaMessage()) }
            }
        }
    }

    fun openDevice(deviceId: String) {
        val device = _ui.value.devices.firstOrNull { it.id == deviceId } ?: return
        sessionsJob?.cancel()
        conversationJob?.cancel()
        activeSessionId = null
        activeDeviceId = null
        conversationReducer = null
        _ui.update {
            it.copy(
                selectedDeviceId = deviceId,
                sessions = emptyList(),
                sessionsLoading = false,
                sessionsError = null,
                conversation = null,
                pairing = null,
            )
        }
        val trust = trustStore?.record(deviceId)
        if ((device.modeHint == "encrypted" || trust?.requireE2ee == true) && trust == null) {
            _ui.update {
                it.copy(
                    sessionsLoading = false,
                    sessionsError = "此设备已启用端到端加密，请先完成端到端配对。",
                )
            }
            return
        }
        refreshSessions()
    }

    fun refreshSessions() {
        val deviceId = _ui.value.selectedDeviceId ?: return
        val device = _ui.value.devices.firstOrNull { it.id == deviceId } ?: return
        if (_ui.value.sessionsLoading) return
        val trust = trustStore?.record(deviceId)
        if ((device.modeHint == "encrypted" || trust?.requireE2ee == true) && trust == null) {
            _ui.update {
                it.copy(sessionsError = "此设备已启用端到端加密，请先完成端到端配对。")
            }
            return
        }
        sessionsJob?.cancel()
        _ui.update { it.copy(sessionsLoading = true, sessionsError = null) }
        sessionsJob = viewModelScope.launch {
            try {
                val sessions = withTunnel(deviceId) { rpc ->
                    AapSessionsClient(rpc, deviceId)
                        .getSessions(limit = 50, summaryOnly = false)
                        .sessions
                        .filter { !it.isHidden }
                        .sortedWith(
                            compareByDescending<AapSession> { it.isPinned }
                                .thenByDescending { it.updatedAt },
                        )
                }
                if (_ui.value.selectedDeviceId != deviceId) return@launch
                _ui.update { it.copy(sessions = sessions, sessionsLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_ui.value.selectedDeviceId == deviceId) {
                    _ui.update {
                        it.copy(
                            sessionsLoading = false,
                            sessionsError = e.aaMessage(),
                        )
                    }
                }
            }
        }
    }

    fun closeDevice() {
        if (_ui.value.conversation != null) {
            closeSession()
            return
        }
        sessionsJob?.cancel()
        pairingJob?.cancel()
        pendingPairingChallenge = null
        closeTunnel()
        _ui.update {
            it.copy(
                selectedDeviceId = null,
                sessions = emptyList(),
                sessionsLoading = false,
                sessionsError = null,
                pairing = null,
            )
        }
    }

    fun openSession(session: AapSession) {
        val deviceId = _ui.value.selectedDeviceId ?: return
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

    fun startPairing() {
        val deviceId = _ui.value.selectedDeviceId ?: return
        val device = _ui.value.devices.firstOrNull { it.id == deviceId } ?: return
        startPairingFor(device.id, device.name)
    }

    fun confirmPairing() {
        val challenge = pendingPairingChallenge ?: return
        val coord = coordinator ?: return
        val pairing = _ui.value.pairing ?: return
        pairingJob?.cancel()
        _ui.update { it.copy(pairing = pairing.copy(phase = "confirming", error = null)) }
        pairingJob = viewModelScope.launch {
            try {
                coord.awaitHostApproval(
                    deviceId = challenge.deviceId,
                    pairingId = challenge.pairingId,
                    initialStatus = "pending_confirm",
                )
                coord.confirmAndVerify(
                    deviceId = challenge.deviceId,
                    devicePub = challenge.devicePub,
                    deviceNameHint = pairing.deviceName,
                ) {
                    val verified = openE2eeTunnelDirect(challenge.deviceId, challenge.devicePub)
                    verified.mesh.close()
                }
                pendingPairingChallenge = null
                _ui.update { it.copy(pairing = null, notice = "端到端加密配对成功。") }
                if (_ui.value.selectedDeviceId == challenge.deviceId) {
                    refreshSessions()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(pairing = it.pairing?.copy(phase = "failed", error = e.aaMessage()))
                }
            }
        }
    }

    fun cancelPairing() {
        pairingJob?.cancel()
        coordinator?.clearPending()
        pendingPairingChallenge = null
        _ui.update { it.copy(pairing = null) }
    }

    override fun onCleared() {
        runCatching { tunnel?.mesh?.close() }
        tunnel = null
        super.onCleared()
    }

    private fun startPairingFor(deviceId: String, deviceName: String) {
        val coord = coordinator ?: run {
            ensureAccountOrNull()
            coordinator
        } ?: return
        pairingJob?.cancel()
        coord.clearPending()
        pendingPairingChallenge = null
        _ui.update {
            it.copy(pairing = AaPairingUi(deviceId = deviceId, deviceName = deviceName, phase = "starting"))
        }
        pairingJob = viewModelScope.launch {
            try {
                val session = coord.start(deviceId, clientLabel = "InstaBox Android")
                _ui.update { it.copy(pairing = it.pairing?.copy(phase = "waiting_host")) }
                var challenge: SasPairingChallenge? = null
                var attempts = 0
                while (isActive && challenge == null && attempts < MAX_PAIRING_POLLS) {
                    val result = coord.poll(deviceId, session.pairingId)
                    if (result.challenge != null) {
                        challenge = result.challenge
                        break
                    }
                    when (result.status) {
                        "rejected" -> throw PairingException(
                            PairingErrorCode.PAIRING_REJECTED,
                            "设备拒绝了配对请求",
                        )
                        "expired" -> throw PairingException(
                            PairingErrorCode.PAIRING_EXPIRED,
                            "配对已超时，请重新发起",
                        )
                        "invalidated" -> throw PairingException(
                            PairingErrorCode.PAIRING_INVALIDATED,
                            "配对校验失败，请重新发起",
                        )
                    }
                    delay(1_000)
                    attempts += 1
                }
                val resolved = challenge
                    ?: throw PairingException(PairingErrorCode.PAIRING_EXPIRED, "等待设备响应超时，请重新发起")
                pendingPairingChallenge = resolved
                _ui.update {
                    it.copy(
                        pairing = it.pairing?.copy(
                            phase = "confirm_code",
                            sasCode = resolved.sasCode,
                            fingerprint = resolved.fingerprint,
                            error = null,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(pairing = it.pairing?.copy(phase = "failed", error = e.aaMessage()))
                }
            }
        }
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

    private fun ensureAccountOrNull(): ControlPlaneClient? {
        if (_ui.value.auth !is AuthState.SignedIn) return null
        return ensureAccount()
    }

    private fun ensureAccount(): ControlPlaneClient {
        val key = auth.accountScopeKey()
        control?.let { existing ->
            if (activeAccountKey == key) return existing
            viewModelScope.launch { runCatching { existing.close() } }
        }
        closeTunnel()
        val created = ControlPlaneClient(auth = auth, okHttpClient = okHttp)
        val store = TrustStore(secureStore = secureStore, accountScope = key)
        control = created
        trustStore = store
        coordinator = SasPairingCoordinator(
            relay = created,
            identity = identityStore,
            trustStore = store,
            platform = "android",
        )
        activeAccountKey = key
        return created
    }

    private fun resetAccountState() {
        devicesJob?.cancel()
        sessionsJob?.cancel()
        conversationJob?.cancel()
        pairingJob?.cancel()
        closeTunnel()
        control?.let { existing ->
            viewModelScope.launch { runCatching { existing.close() } }
        }
        control = null
        coordinator = null
        trustStore = null
        activeAccountKey = null
        activeSessionId = null
        activeDeviceId = null
        conversationReducer = null
        pendingPairingChallenge = null
        _ui.update {
            it.copy(
                devices = emptyList(),
                devicesLoading = false,
                devicesError = null,
                selectedDeviceId = null,
                sessions = emptyList(),
                sessionsLoading = false,
                sessionsError = null,
                conversation = null,
                pairing = null,
                notice = null,
            )
        }
    }

    private fun normalizeServerUrl(raw: String): String? = try {
        ControlHttpClient.normalizeServerUrl(raw)
    } catch (e: Exception) {
        _ui.update { it.copy(loginError = e.message ?: "服务器地址无效") }
        null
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
        val c = ensureAccount()
        val trust = trustStore?.record(deviceId)
        val device = _ui.value.devices.firstOrNull { it.id == deviceId }
        if ((device?.modeHint == "encrypted" || trust?.requireE2ee == true) && trust == null) {
            throw IllegalStateException("此设备已启用端到端加密，请先完成端到端配对。")
        }
        val grant = c.openTunnel(deviceId = deviceId, e2eKey = trust?.devicePub)
        val isE2eCredential = grant.credential.startsWith("mtun_e2e.") ||
            grant.credential.startsWith("mtun_e2e_")
        val options = if (trust != null && (trust.requireE2ee || isE2eCredential)) {
            if (!isE2eCredential) {
                throw IllegalStateException("设备要求端到端加密，但服务端返回了明文隧道。")
            }
            MeshOptions(
                tunnel = grant.credential,
                e2eKey = trust.devicePub,
                e2eIdentity = E2EIdentity(
                    privateKey = identityStore.privateKey(),
                    instanceId = deviceId,
                ),
                httpClient = okHttp,
            )
        } else {
            if (isE2eCredential) {
                throw IllegalStateException("该设备需要端到端加密配对后才能连接。")
            }
            MeshOptions(tunnel = grant.credential, httpClient = okHttp)
        }
        val mesh = Mesh(Router(ControlPlaneClient.toWebSocketUrl(grant.routerUrl)), options)
        try {
            mesh.connect()
        } catch (e: Throwable) {
            runCatching { mesh.close() }
            throw e
        }
        val expiresAt = runCatching { Instant.parse(grant.expiresAt).toEpochMilli() }
            .getOrDefault(System.currentTimeMillis() + 3_600_000L)
        return DeviceTunnel(deviceId, mesh, expiresAt).also { tunnel = it }
    }

    private suspend fun openE2eeTunnelDirect(deviceId: String, devicePub: String): DeviceTunnel {
        val c = ensureAccount()
        val grant = c.openTunnel(deviceId = deviceId, e2eKey = devicePub)
        val isE2eCredential = grant.credential.startsWith("mtun_e2e.") ||
            grant.credential.startsWith("mtun_e2e_")
        if (!isE2eCredential) {
            throw IllegalStateException("服务端返回了明文隧道，已中止配对验证。")
        }
        val mesh = Mesh(
            Router(ControlPlaneClient.toWebSocketUrl(grant.routerUrl)),
            MeshOptions(
                tunnel = grant.credential,
                e2eKey = devicePub,
                e2eIdentity = E2EIdentity(
                    privateKey = identityStore.privateKey(),
                    instanceId = deviceId,
                ),
                httpClient = okHttp,
            ),
        )
        try {
            mesh.connect()
        } catch (e: Throwable) {
            runCatching { mesh.close() }
            throw e
        }
        val expiresAt = runCatching { Instant.parse(grant.expiresAt).toEpochMilli() }
            .getOrDefault(System.currentTimeMillis() + 3_600_000L)
        return DeviceTunnel(deviceId, mesh, expiresAt)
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
        is ControlHttpException -> message
        is MeshCallException -> message?.takeIf { it.isNotBlank() } ?: code
        is PairingException -> message
        else -> message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName
    }

    private class DeviceTunnel(
        val deviceId: String,
        val mesh: Mesh,
        val expiresAtMs: Long,
    )

    private class SessionGone : Exception()

    private companion object {
        const val MAX_PAIRING_POLLS = 300
        const val MAX_CONVERSATION_RETRIES = 3
        const val TUNNEL_FRESH_MARGIN_MS = 60_000L

        val RETRYABLE_TUNNEL_CODES = setOf(
            ErrorCode.UNAUTHENTICATED,
            ErrorCode.UNAVAILABLE,
            ErrorCode.DEADLINE_EXCEEDED,
        )
    }
}
