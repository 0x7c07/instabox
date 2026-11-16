package sh.instabox.app.data

import kotlinx.serialization.Serializable

@Serializable
data class MachineList(
    val machines: List<Machine> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
data class Machine(
    val id: String,
    val name: String,
    val state: String,
    val desiredState: String = "",
    val operationId: String? = null,
    val spec: MachineSpec? = null,
    val runtime: MachineRuntime? = null,
    val autoSuspendAfterSeconds: Int? = null,
    val orgId: String? = null,
    val createdAt: String? = null,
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
data class MachineSpec(
    val vcpus: Int = 0,
    val memMiB: Int = 0,
)

@Serializable
data class MachineRuntime(
    val ready: Boolean = false,
    val processesPreserved: Boolean? = null,
)

@Serializable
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
data class ApiError(
    val code: String = "error",
    val message: String = "",
    val retryable: Boolean = false,
    val operationId: String? = null,
)

@Serializable
data class ErrorEnvelope(
    val error: ApiError,
)

@Serializable
data class Me(
    val userId: Long = 0,
    val login: String = "",
    val name: String? = null,
    val email: String? = null,
    val orgId: String? = null,
    val allowedSpecs: List<MachineSpec> = emptyList(),
)

