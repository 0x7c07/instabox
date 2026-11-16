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
import sh.instabox.app.data.InstaboxApi
import sh.instabox.app.data.KeyStore
import sh.instabox.app.data.Machine
import sh.instabox.app.data.Me
import sh.instabox.app.data.Operation

data class UiState(
    val apiKey: String? = null,
    val me: Me? = null,
    val machines: List<Machine> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val operation: String? = null,
    val error: String? = null,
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.friendly()) }
            } finally {
                _state.update { it.copy(refreshing = false) }
            }
        }
    }

    fun create(name: String, templateId: String) {
        val key = _state.value.apiKey ?: return
        if (_state.value.operation != null) return

        _state.update { it.copy(operation = "创建机器…", error = null) }
        viewModelScope.launch {
            try {
                finish(key, api.createMachine(key, name, templateId), "创建")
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
        _state.update { it.copy(machines = machines) }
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
