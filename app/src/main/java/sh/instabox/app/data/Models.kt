package sh.instabox.app.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class MachineList(
    val machines: List<Machine> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
@Immutable
data class Machine(
    val id: String,
    val name: String,
    val state: String,
    val desiredState: String = "",
    val operationId: String? = null,
    val template: TemplateRef? = null,
    val spec: MachineSpec? = null,
    val storage: Storage? = null,
    val runtime: MachineRuntime? = null,
    val autoSuspendAfterSeconds: Int? = null,
    val maxRunMinutes: Int? = null,
    val guestUser: String? = null,
    val orgId: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val readyAt: String? = null,
    val lastError: ApiError? = null,
) {
    val isTransitional: Boolean
        get() = state in TRANSITIONAL_STATES

    companion object {
        val TRANSITIONAL_STATES = setOf(
            "creating",
            "starting",
            "stopping",
            "suspending",
            "resuming",
            "deleting",
        )
    }
}

@Serializable
@Immutable
data class MachineSpec(
    val vcpus: Int = 0,
    val memMiB: Int = 0,
    val persistentDiskGiB: Int? = null,
    val rootDiskGiB: Int? = null,
)

@Serializable
@Immutable
data class MachineRuntime(
    val ready: Boolean = false,
    val processesPreserved: Boolean? = null,
)

@Serializable
@Immutable
data class Operation(
    val id: String,
    val machineId: String = "",
    val type: String = "",
    val state: String,
    val phase: String? = null,
    val error: ApiError? = null,
    val machine: Machine? = null,
) {
    val isDone: Boolean
        get() = state == "succeeded" || state == "failed"
}

@Serializable
@Immutable
data class ApiError(
    val code: String = "error",
    val message: String = "",
    val retryable: Boolean = false,
    val operationId: String? = null,
)

@Serializable
@Immutable
data class ErrorEnvelope(
    val error: ApiError,
)

@Serializable
@Immutable
data class Me(
    val userId: Long = 0,
    val login: String = "",
    val name: String? = null,
    val email: String? = null,
    val orgId: String? = null,
    val allowedSpecs: List<MachineSpec> = emptyList(),
)

@Serializable
@Immutable
data class TemplateRef(
    val id: String = "",
    val version: String = "",
    val digest: String = "",
)

@Serializable
@Immutable
data class Storage(
    val sizeGiB: Int = 0,
    val mountPath: String = "/data",
    val persistent: Boolean = true,
    val synced: Boolean = true,
    val snapshotSeq: Long? = null,
)

@Serializable
@Immutable
data class Template(
    val id: String,
    val version: String = "",
    val digest: String = "",
    val description: String? = null,
    val defaultSpec: MachineSpec? = null,
    val sizes: List<MachineSpec> = emptyList(),
    val creatable: Boolean? = null,
    val hidden: Boolean? = null,
    val latest: Boolean? = null,
    val default: Boolean? = null,
    val restricted: Boolean? = null,
    val staged: Boolean? = null,
    val gpu: Boolean = false,
    val os: String? = null,
)

@Serializable
@Immutable
data class TemplateList(
    val templates: List<Template> = emptyList(),
)

@Serializable
@Immutable
data class PublicPort(
    val id: String = "",
    val machineId: String = "",
    val port: Int = 0,
    val name: String = "",
    val protocol: String = "http",
    val url: String = "",
    val address: String? = null,
    val access: String = "public",
    val token: String? = null,
    val tokenUrl: String? = null,
    val createdAt: String? = null,
)

@Serializable
@Immutable
data class PublicPortList(
    val enabled: Boolean = true,
    val ports: List<PublicPort> = emptyList(),
)

@Serializable
@Immutable
data class ExecResult(
    val stdout: String = "",
    val stderr: String = "",
    val exitCode: Int = 0,
    val signal: String? = null,
    val timedOut: Boolean = false,
    val truncated: Boolean = false,
    val invalidUtf8: Boolean = false,
    val oomKilled: Boolean = false,
)

@Serializable
@Immutable
data class Desktop(
    val kind: String? = null,
    val installed: Boolean = false,
    val installing: Boolean = false,
    val running: Boolean = false,
    val failed: Boolean = false,
    val log: String? = null,
    val controller: String? = null,
    val yours: Boolean = false,
    val controlError: String? = null,
    val agentPausable: Boolean = false,
    val hint: String? = null,
)

@Serializable
@Immutable
data class DesktopStream(
    val url: String = "",
    val expiresAt: String? = null,
)

@Serializable
@Immutable
data class SSHToken(
    val id: String = "",
    val name: String = "",
    val machineId: String = "",
    val host: String = "",
    val port: Int = 22,
    val token: String = "",
    val command: String = "",
    val moshCommand: String? = null,
    val expiresAt: String? = null,
    val hostKeyFingerprint: String? = null,
)

@Serializable
@Immutable
data class Snapshot(
    val id: String,
    val name: String,
    val status: String = "ready",
    val description: String? = null,
    val orgId: String? = null,
    val sourceMachineId: String = "",
    val error: String? = null,
    val createdAt: String? = null,
    val rootSizeBytes: Long? = null,
    val dataSizeBytes: Long? = null,
    val defaultSpec: MachineSpec? = null,
    val template: TemplateRef? = null,
    val guestUser: String? = null,
)

@Serializable
@Immutable
data class SnapshotList(
    val snapshots: List<Snapshot> = emptyList(),
)

