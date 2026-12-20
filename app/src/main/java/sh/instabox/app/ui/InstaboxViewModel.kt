package sh.instabox.app.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sh.instabox.app.data.ApiError
import sh.instabox.app.data.ApiException
import sh.instabox.app.data.Desktop
import sh.instabox.app.data.DesktopStream
import sh.instabox.app.data.InstaboxApi
import sh.instabox.app.data.KeyStore
import sh.instabox.app.data.Machine
import sh.instabox.app.data.Me
import sh.instabox.app.data.Operation
import sh.instabox.app.data.PublicPort
import sh.instabox.app.data.SSHToken
import sh.instabox.app.data.Snapshot
import sh.instabox.app.data.Template

@Immutable
data class CreateRequest(
    val name: String,
    val templateId: String? = null,
    val vcpus: Int? = null,
    val memMiB: Int? = null,
    val snapshotId: String? = null,
)

@Immutable
data class ExecOutput(
    val command: String,
    val stdout: String = "",
    val stderr: String = "",
    val exitCode: Int? = null,
    val timedOut: Boolean = false,
    val truncated: Boolean = false,
    val running: Boolean = false,
    val error: String? = null,
)

@Immutable
data class UiState(
    val apiKey: String? = null,
    val me: Me? = null,
    val machines: List<Machine> = emptyList(),
    val templates: List<Template> = emptyList(),
    val snapshots: List<Snapshot> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val operation: String? = null,
    val error: String? = null,
    val notice: String? = null,
    val detail: Machine? = null,
    val detailLoading: Boolean = false,
    val detailBusy: String? = null,
    val ports: List<PublicPort> = emptyList(),
    val portsEnabled: Boolean = true,
    val desktop: Desktop? = null,
    val desktopLink: DesktopStream? = null,
    val sshToken: SSHToken? = null,
    val lastPort: PublicPort? = null,
    val exec: ExecOutput? = null,
)

class InstaboxViewModel(application: Application) : AndroidViewModel(application) {
    private val store = KeyStore(application)
    private val api = InstaboxApi()
    private val _state = MutableStateFlow(UiState(apiKey = store.apiKey))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val sessionParent = viewModelScope.coroutineContext[Job]
    private var sessionJob = SupervisorJob(sessionParent)
    // Bumped whenever the detail screen is opened or closed so stale detail responses are dropped.
    private var detailGeneration = 0

    init {
        store.apiKey?.let { connect(it, remember = false) }
    }

    // All requests are children of the current session so logout can cancel in-flight work.
    private fun launchSession(block: suspend CoroutineScope.() -> Unit): Job =
        CoroutineScope(viewModelScope.coroutineContext + sessionJob).launch(block = block)

    fun connect(rawKey: String, remember: Boolean = true) {
        val key = rawKey.trim()
        if (key.isEmpty()) {
            _state.update { it.copy(error = "请输入 API Key") }
            return
        }
        if (_state.value.loading) return

        _state.update { it.copy(loading = true, error = null) }
        launchSession {
            try {
                val me = api.me(key)
                if (remember) store.apiKey = key
                _state.update { it.copy(apiKey = key, me = me, loading = false) }
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val credentialError = !remember &&
                    e is ApiException &&
                    e.apiError.code in CREDENTIAL_ERRORS
                if (credentialError) store.apiKey = null
                _state.update {
                    it.copy(
                        apiKey = if (credentialError) null else it.apiKey,
                        me = if (credentialError) null else it.me,
                        loading = false,
                        error = e.friendly(),
                    )
                }
            }
        }
    }

    fun refresh() {
        val key = _state.value.apiKey ?: return
        if (_state.value.refreshing) return
        if (_state.value.operation != null || _state.value.detailBusy != null) return

        _state.update { it.copy(refreshing = true, error = null) }
        launchSession {
            try {
                reload(key)
                val detail = _state.value.detail
                if (detail != null) {
                    val generation = detailGeneration
                    coroutineScope {
                        launch { refreshDetail(key, detail.id, generation, silent = true) }
                        launch { loadPorts(key, detail.id, generation, silent = true) }
                    }
                    loadDesktop(key, detail.id, generation, silent = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                if (isActive) _state.update { it.copy(refreshing = false) }
            }
        }
    }

    fun openMachine(machine: Machine) {
        val key = _state.value.apiKey ?: return
        detailGeneration += 1
        val generation = detailGeneration
        _state.update {
            it.copy(
                detail = machine,
                detailLoading = true,
                detailBusy = null,
                ports = emptyList(),
                desktop = null,
                desktopLink = null,
                sshToken = null,
                lastPort = null,
                exec = null,
                error = null,
            )
        }
        launchSession {
            coroutineScope {
                launch { refreshDetail(key, machine.id, generation, silent = false) }
                launch { loadPorts(key, machine.id, generation, silent = true) }
            }
            loadDesktop(key, machine.id, generation, silent = true)
        }
    }

    fun closeMachine() {
        detailGeneration += 1
        _state.update {
            it.copy(
                detail = null,
                detailLoading = false,
                detailBusy = null,
                ports = emptyList(),
                desktop = null,
                desktopLink = null,
                sshToken = null,
                lastPort = null,
                exec = null,
            )
        }
    }

    fun create(request: CreateRequest) = launchOperation("创建机器…") { key ->
        finish(
            key,
            api.createMachine(
                key = key,
                name = request.name,
                templateId = request.templateId,
                vcpus = request.vcpus,
                memMiB = request.memMiB,
                snapshotId = request.snapshotId,
            ),
            "创建",
        )
    }

    fun start(machine: Machine) = perform(machine, "start", "启动")

    fun pause(machine: Machine) = perform(machine, "suspend", "暂停")

    fun resume(machine: Machine) = perform(machine, "resume", "恢复")

    fun stop(machine: Machine) = perform(machine, "stop", "停止")

    fun delete(machine: Machine) = launchOperation("删除 ${machine.name}…") { key ->
        finish(key, api.deleteMachine(key, machine.id), "删除")
        if (_state.value.detail?.id == machine.id) closeMachine()
    }

    fun runCommand(command: String, cwd: String) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return
        if (_state.value.operation != null) return
        if (_state.value.refreshing) return
        if (machine.state != "running") {
            _state.update { it.copy(error = "机器未运行，请先启动") }
            return
        }
        val generation = detailGeneration

        _state.update {
            it.copy(
                detailBusy = "执行命令…",
                exec = ExecOutput(command = command, running = true),
                error = null,
            )
        }
        launchSession {
            try {
                val result = api.exec(key, machine.id, command, cwd)
                updateIfCurrentDetail(machine.id, generation) {
                    it.copy(
                        exec = ExecOutput(
                            command = command,
                            stdout = result.stdout,
                            stderr = result.stderr,
                            exitCode = result.exitCode,
                            timedOut = result.timedOut,
                            truncated = result.truncated,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) {
                    updateIfCurrentDetail(machine.id, generation) {
                        it.copy(exec = ExecOutput(command = command, error = e.friendly()))
                    }
                }
            } finally {
                if (isActive) {
                    updateIfCurrentDetail(machine.id, generation) { it.copy(detailBusy = null) }
                }
            }
        }
    }

    fun publishPort(port: Int, name: String, isPrivate: Boolean) {
        val machine = _state.value.detail ?: return
        launchDetailTask("发布端口 $port…") { key, detailId, generation ->
            val result = api.publishPort(
                key = key,
                machineId = machine.id,
                port = port,
                name = name,
                access = if (isPrivate) "private" else "public",
            )
            updateIfCurrentDetail(detailId, generation) {
                it.copy(
                    ports = it.ports.filterNot { p -> p.port == port } + result,
                    lastPort = result,
                    notice = if (result.tokenUrl != null) {
                        "私密端口已发布，tokenUrl 只显示这一次，请立即复制。"
                    } else {
                        "端口 $port 已发布：${result.url}"
                    },
                )
            }
        }
    }

    fun unpublishPort(port: Int) {
        val machine = _state.value.detail ?: return
        launchDetailTask("取消端口 $port…") { key, detailId, generation ->
            api.unpublishPort(key, machine.id, port)
            updateIfCurrentDetail(detailId, generation) {
                it.copy(
                    ports = it.ports.filterNot { p -> p.port == port },
                    lastPort = it.lastPort?.takeIf { p -> p.port != port },
                    notice = "端口 $port 已取消发布",
                )
            }
        }
    }

    fun desktopAction(action: String) {
        if (_state.value.apiKey == null) return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return
        if (_state.value.refreshing) return
        if (machine.state != "running") {
            _state.update { it.copy(error = "机器未运行，请先启动") }
            return
        }
        launchDetailTask("桌面：$action…") { key, detailId, generation ->
            val desktop = api.desktop(key, machine.id, action)
            updateIfCurrentDetail(detailId, generation) {
                it.copy(
                    desktop = desktop,
                    notice = desktop.hint,
                )
            }
        }
    }

    fun fetchDesktopLink() {
        val machine = _state.value.detail ?: return
        launchDetailTask("生成桌面链接…") { key, detailId, generation ->
            val link = api.desktopStream(key, machine.id)
            updateIfCurrentDetail(detailId, generation) {
                it.copy(
                    desktopLink = link,
                    notice = "桌面观看链接已生成，1 小时内有效。",
                )
            }
        }
    }

    fun issueSshToken() {
        val machine = _state.value.detail ?: return
        launchDetailTask("生成 SSH token…") { key, detailId, generation ->
            val token = api.sshToken(key, machine.id)
            updateIfCurrentDetail(detailId, generation) {
                it.copy(
                    sshToken = token,
                    notice = "SSH token 只显示这一次，请立即复制登录命令。",
                )
            }
        }
    }

    fun createSnapshot(name: String, rootOnly: Boolean) {
        val machine = _state.value.detail ?: return
        launchDetailTask("保存快照…") { key, _, _ ->
            val snapshot = api.createSnapshot(key, machine.id, name, rootOnly = rootOnly)
            _state.update {
                it.copy(
                    snapshots = it.snapshots.filterNot { s -> s.id == snapshot.id } + snapshot,
                    notice = if (snapshot.status == "ready") {
                        "快照 ${snapshot.name} 已保存"
                    } else {
                        "快照 ${snapshot.name} 正在保存，稍后刷新"
                    },
                )
            }
        }
    }

    fun deleteSnapshot(snapshot: Snapshot) {
        launchDetailTask("删除快照 ${snapshot.name}…") { key, _, _ ->
            api.deleteSnapshot(key, snapshot.id)
            _state.update {
                it.copy(
                    snapshots = it.snapshots.filterNot { s -> s.id == snapshot.id },
                    notice = "快照 ${snapshot.name} 已删除",
                )
            }
        }
    }

    fun restore(snapshot: Snapshot) {
        val machine = _state.value.detail ?: return
        launchOperation("恢复 ${snapshot.name}…") { key ->
            finish(key, api.restore(key, machine.id, snapshot.id), "恢复")
        }
    }

    fun logout() {
        sessionJob.cancel()
        sessionJob = SupervisorJob(sessionParent)
        detailGeneration += 1
        store.apiKey = null
        _state.value = UiState()
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun perform(machine: Machine, action: String, label: String) =
        launchOperation("$label ${machine.name}…") { key ->
            finish(key, api.machineAction(key, machine.id, action), label)
        }

    private fun launchOperation(label: String, block: suspend (String) -> Unit) {
        val key = _state.value.apiKey ?: return
        if (_state.value.operation != null || _state.value.detailBusy != null) return
        if (_state.value.refreshing) return

        _state.update { it.copy(operation = label, error = null) }
        launchSession {
            try {
                block(key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) _state.update { it.copy(error = e.friendly()) }
            } finally {
                if (isActive) _state.update { it.copy(operation = null) }
            }
        }
    }

    private fun launchDetailTask(
        label: String,
        block: suspend (key: String, detailId: String?, generation: Int) -> Unit,
    ) {
        val key = _state.value.apiKey ?: return
        if (_state.value.detailBusy != null) return
        if (_state.value.operation != null) return
        if (_state.value.refreshing) return
        val detailId = _state.value.detail?.id
        val generation = detailGeneration

        _state.update { it.copy(detailBusy = label, error = null) }
        launchSession {
            try {
                block(key, detailId, generation)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) {
                    updateIfCurrentDetail(detailId, generation) { it.copy(error = e.friendly()) }
                }
            } finally {
                if (isActive) {
                    updateIfCurrentDetail(detailId, generation) { it.copy(detailBusy = null) }
                }
            }
        }
    }

    private fun isScopeCurrent(state: UiState, detailId: String?, generation: Int): Boolean =
        generation == detailGeneration && state.detail?.id == detailId

    private fun updateIfCurrentDetail(
        detailId: String?,
        generation: Int,
        transform: (UiState) -> UiState,
    ) {
        _state.update {
            if (isScopeCurrent(it, detailId, generation)) transform(it) else it
        }
    }

    private suspend fun finish(key: String, initial: Operation, label: String) {
        val done = follow(key, initial, label)
        if (done.state == "failed") {
            throw ApiException(
                done.error ?: ApiError(
                    code = "operation_failed",
                    message = "$label 失败",
                ),
            )
        }
        reload(key)
        val detail = _state.value.detail
        if (detail != null) {
            refreshDetail(key, detail.id, detailGeneration, silent = true)
        }
    }

    private suspend fun follow(key: String, initial: Operation, label: String): Operation {
        var current = initial
        var failures = 0
        repeat(240) {
            if (current.isDone) return current
            val phase = current.phase?.takeIf { it.isNotBlank() } ?: current.state
            _state.update { it.copy(operation = "$label · $phase") }
            delay(1_500)
            try {
                current = api.operation(key, current.id)
                failures = 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += 1
                val retryable = e !is ApiException || e.apiError.retryable
                if (!retryable || failures >= MAX_POLL_FAILURES) throw e
            }
        }
        throw IllegalStateException("操作超时，请稍后刷新")
    }

    private suspend fun reload(key: String) = coroutineScope {
        val machinesDeferred = async { api.machines(key) }
        val templatesDeferred = async { fetchOrNull { api.templates(key) } }
        val snapshotsDeferred = async { fetchOrNull { api.snapshots(key) } }

        val machines = machinesDeferred.await()
        val templates = templatesDeferred.await() ?: _state.value.templates
        val snapshots = snapshotsDeferred.await() ?: _state.value.snapshots
        _state.update {
            it.copy(
                machines = machines,
                templates = templates,
                snapshots = snapshots.sortedByDescending { s -> s.createdAt.orEmpty() },
            )
        }
    }

    private suspend fun <T> fetchOrNull(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun refreshDetail(
        key: String,
        machineId: String,
        generation: Int,
        silent: Boolean,
    ) {
        try {
            val machine = api.machine(key, machineId)
            _state.update {
                if (!isScopeCurrent(it, machineId, generation)) {
                    it
                } else {
                    it.copy(detail = machine, detailLoading = false)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                when {
                    !isScopeCurrent(it, machineId, generation) -> it
                    silent -> it.copy(detailLoading = false)
                    else -> it.copy(detailLoading = false, error = e.friendly())
                }
            }
        }
    }

    private suspend fun loadPorts(
        key: String,
        machineId: String,
        generation: Int,
        silent: Boolean,
    ) {
        if (!isScopeCurrent(_state.value, machineId, generation)) return
        try {
            val result = api.ports(key, machineId)
            _state.update {
                if (!isScopeCurrent(it, machineId, generation)) {
                    it
                } else {
                    it.copy(
                        ports = result.ports.sortedBy { p -> p.port },
                        portsEnabled = result.enabled,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!silent) {
                updateIfCurrentDetail(machineId, generation) { it.copy(error = e.friendly()) }
            }
        }
    }

    private suspend fun loadDesktop(
        key: String,
        machineId: String,
        generation: Int,
        silent: Boolean,
    ) {
        val current = _state.value
        if (!isScopeCurrent(current, machineId, generation)) return
        if (current.detail?.state != "running") return
        try {
            val desktop = api.desktop(key, machineId, "status")
            _state.update {
                if (!isScopeCurrent(it, machineId, generation)) {
                    it
                } else {
                    it.copy(desktop = desktop)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!silent) {
                updateIfCurrentDetail(machineId, generation) { it.copy(error = e.friendly()) }
            }
        }
    }

    private fun Throwable.friendly(): String = when (this) {
        is ApiException -> "${apiError.code}: ${apiError.message}"
        else -> message?.takeIf { it.isNotBlank() } ?: "网络请求失败"
    }

    private companion object {
        const val MAX_POLL_FAILURES = 3

        val CREDENTIAL_ERRORS = setOf(
            "missing_key",
            "malformed_key",
            "invalid_key",
            "expired_key",
            "revoked_key",
            "session_expired",
            "unauthenticated",
        )
    }
}
