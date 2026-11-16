package sh.instabox.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

data class CreateRequest(
    val name: String,
    val templateId: String? = null,
    val vcpus: Int? = null,
    val memMiB: Int? = null,
    val snapshotId: String? = null,
)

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

    init {
        store.apiKey?.let { connect(it, remember = false) }
    }

    fun connect(rawKey: String, remember: Boolean = true) {
        val key = rawKey.trim()
        if (key.isEmpty()) {
            _state.update { it.copy(error = "请输入 API Key") }
            return
        }
        if (_state.value.loading) return

        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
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

        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            try {
                reload(key)
                refreshDetail(key, silent = true)
                _state.value.detail?.let { machine ->
                    loadPorts(key, machine.id, silent = true)
                    loadDesktop(key, machine.id, silent = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(refreshing = false) }
            }
        }
    }

    fun openMachine(machine: Machine) {
        val key = _state.value.apiKey ?: return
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
        viewModelScope.launch {
            refreshDetail(key, silent = false)
            loadPorts(key, machine.id, silent = true)
            loadDesktop(key, machine.id, silent = true)
        }
    }

    fun closeMachine() {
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

    fun create(request: CreateRequest) {
        val key = _state.value.apiKey ?: return
        if (_state.value.operation != null) return

        _state.update { it.copy(operation = "创建机器…", error = null) }
        viewModelScope.launch {
            try {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(operation = null) }
            }
        }
    }

    fun start(machine: Machine) = perform(machine, "start", "启动")

    fun pause(machine: Machine) = perform(machine, "suspend", "暂停")

    fun resume(machine: Machine) = perform(machine, "resume", "恢复")

    fun stop(machine: Machine) = perform(machine, "stop", "停止")

    fun delete(machine: Machine) {
        val key = _state.value.apiKey ?: return
        if (_state.value.operation != null) return

        _state.update { it.copy(operation = "删除 ${machine.name}…", error = null) }
        viewModelScope.launch {
            try {
                finish(key, api.deleteMachine(key, machine.id), "删除")
                if (_state.value.detail?.id == machine.id) closeMachine()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(operation = null) }
            }
        }
    }

    fun runCommand(command: String, cwd: String) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return
        if (machine.state != "running") {
            _state.update { it.copy(error = "机器未运行，请先启动") }
            return
        }

        _state.update {
            it.copy(
                detailBusy = "执行命令…",
                exec = ExecOutput(command = command, running = true),
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = api.exec(key, machine.id, command, cwd)
                _state.update {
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
                _state.update {
                    it.copy(exec = ExecOutput(command = command, error = e.friendly()))
                }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun publishPort(port: Int, name: String, isPrivate: Boolean) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return

        _state.update { it.copy(detailBusy = "发布端口 $port…", error = null) }
        viewModelScope.launch {
            try {
                val result = api.publishPort(
                    key = key,
                    machineId = machine.id,
                    port = port,
                    name = name,
                    access = if (isPrivate) "private" else "public",
                )
                _state.update {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun unpublishPort(port: Int) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return

        _state.update { it.copy(detailBusy = "取消端口 $port…", error = null) }
        viewModelScope.launch {
            try {
                api.unpublishPort(key, machine.id, port)
                _state.update {
                    it.copy(
                        ports = it.ports.filterNot { p -> p.port == port },
                        lastPort = it.lastPort?.takeIf { p -> p.port != port },
                        notice = "端口 $port 已取消发布",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun desktopAction(action: String) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return
        if (machine.state != "running") {
            _state.update { it.copy(error = "机器未运行，请先启动") }
            return
        }

        _state.update {
            it.copy(detailBusy = "桌面：$action…", error = null)
        }
        viewModelScope.launch {
            try {
                val desktop = api.desktop(key, machine.id, action)
                _state.update {
                    it.copy(
                        desktop = desktop,
                        notice = desktop.hint,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun fetchDesktopLink() {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return

        _state.update { it.copy(detailBusy = "生成桌面链接…", error = null) }
        viewModelScope.launch {
            try {
                val link = api.desktopStream(key, machine.id)
                _state.update {
                    it.copy(
                        desktopLink = link,
                        notice = "桌面观看链接已生成，1 小时内有效。",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun issueSshToken() {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return

        _state.update { it.copy(detailBusy = "生成 SSH token…", error = null) }
        viewModelScope.launch {
            try {
                val token = api.sshToken(key, machine.id)
                _state.update {
                    it.copy(
                        sshToken = token,
                        notice = "SSH token 只显示这一次，请立即复制登录命令。",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun createSnapshot(name: String, rootOnly: Boolean) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.detailBusy != null) return

        _state.update { it.copy(detailBusy = "保存快照…", error = null) }
        viewModelScope.launch {
            try {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun deleteSnapshot(snapshot: Snapshot) {
        val key = _state.value.apiKey ?: return
        if (_state.value.detailBusy != null) return

        _state.update { it.copy(detailBusy = "删除快照 ${snapshot.name}…", error = null) }
        viewModelScope.launch {
            try {
                api.deleteSnapshot(key, snapshot.id)
                _state.update {
                    it.copy(
                        snapshots = it.snapshots.filterNot { s -> s.id == snapshot.id },
                        notice = "快照 ${snapshot.name} 已删除",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(detailBusy = null) }
            }
        }
    }

    fun restore(snapshot: Snapshot) {
        val key = _state.value.apiKey ?: return
        val machine = _state.value.detail ?: return
        if (_state.value.operation != null) return

        _state.update { it.copy(operation = "恢复 ${snapshot.name}…", error = null) }
        viewModelScope.launch {
            try {
                finish(key, api.restore(key, machine.id, snapshot.id), "恢复")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(operation = null) }
            }
        }
    }

    fun logout() {
        store.apiKey = null
        _state.value = UiState()
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun perform(machine: Machine, action: String, label: String) {
        val key = _state.value.apiKey ?: return
        if (_state.value.operation != null) return

        _state.update { it.copy(operation = "$label ${machine.name}…", error = null) }
        viewModelScope.launch {
            try {
                finish(key, api.machineAction(key, machine.id, action), label)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(operation = null) }
            }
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
        refreshDetail(key, silent = true)
    }

    private suspend fun follow(key: String, initial: Operation, label: String): Operation {
        var current = initial
        repeat(240) {
            if (current.isDone) return current
            val phase = current.phase?.takeIf { it.isNotBlank() } ?: current.state
            _state.update { it.copy(operation = "$label · $phase") }
            delay(1_500)
            current = api.operation(key, current.id)
        }
        throw IllegalStateException("操作超时，请稍后刷新")
    }

    private suspend fun reload(key: String) {
        val machines = api.machines(key)
        val templates = runCatching { api.templates(key) }
            .getOrElse { _state.value.templates }
        val snapshots = runCatching { api.snapshots(key) }
            .getOrElse { _state.value.snapshots }
        _state.update {
            it.copy(
                machines = machines,
                templates = templates,
                snapshots = snapshots.sortedByDescending { s -> s.createdAt.orEmpty() },
            )
        }
    }

    private suspend fun refreshDetail(key: String, silent: Boolean) {
        val current = _state.value.detail ?: return
        try {
            val machine = api.machine(key, current.id)
            _state.update { it.copy(detail = machine, detailLoading = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (silent) {
                _state.update { it.copy(detailLoading = false) }
            } else {
                _state.update { it.copy(detailLoading = false, error = e.friendly()) }
            }
        }
    }

    private suspend fun loadPorts(key: String, machineId: String, silent: Boolean) {
        try {
            val result = api.ports(key, machineId)
            _state.update {
                if (it.detail?.id != machineId) {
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
            if (!silent) _state.update { it.copy(error = e.friendly()) }
        }
    }

    private suspend fun loadDesktop(key: String, machineId: String, silent: Boolean) {
        if (_state.value.detail?.state != "running") return
        try {
            val desktop = api.desktop(key, machineId, "status")
            _state.update {
                if (it.detail?.id != machineId) it else it.copy(desktop = desktop)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!silent) _state.update { it.copy(error = e.friendly()) }
        }
    }

    private fun Throwable.friendly(): String = when (this) {
        is ApiException -> "${apiError.code}: ${apiError.message}"
        else -> message?.takeIf { it.isNotBlank() } ?: "网络请求失败"
    }

    private companion object {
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
