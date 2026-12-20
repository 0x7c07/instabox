package sh.instabox.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class InstaboxApi(
    private val baseUrl: String = "https://api.instabox.sh",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    init {
        require(baseUrl.startsWith("https://")) { "API base URL must use HTTPS" }
    }

    private val json = Json {
        ignoreUnknownKeys = true
    }

    // OkHttpClient.newBuilder() shares the connection pool and dispatcher, so caching the
    // exec clients only avoids re-allocating a builder on every command.
    private val execClients = ConcurrentHashMap<Long, OkHttpClient>()

    suspend fun me(key: String): Me =
        get("/v1/me", key, Me.serializer())

    suspend fun machines(key: String): List<Machine> =
        get("/v1/machines?limit=100", key, MachineList.serializer()).machines

    suspend fun machine(key: String, machineId: String): Machine =
        get("/v1/machines/$machineId", key, Machine.serializer())

    suspend fun templates(key: String): List<Template> =
        get("/v1/templates", key, TemplateList.serializer()).templates

    suspend fun createMachine(
        key: String,
        name: String?,
        templateId: String? = null,
        vcpus: Int? = null,
        memMiB: Int? = null,
        snapshotId: String? = null,
    ): Operation {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            templateId?.let { put("templateId", it) }
            snapshotId?.let { put("snapshotId", it) }
            if (vcpus != null && memMiB != null) {
                put("vcpus", vcpus)
                put("memMiB", memMiB)
            }
            put("desiredState", "running")
        }.toString()
        return send(
            method = "POST",
            path = "/v1/machines",
            key = key,
            deserializer = Operation.serializer(),
            body = body,
            idempotencyKey = newIdempotencyKey(),
        )
    }

    suspend fun exec(
        key: String,
        machineId: String,
        cmd: String,
        cwd: String? = null,
        timeoutSeconds: Int = 120,
    ): ExecResult {
        val body = buildJsonObject {
            put("cmd", cmd)
            cwd?.takeIf { it.isNotBlank() }?.let { put("cwd", it) }
            put("timeoutSeconds", timeoutSeconds)
        }.toString()
        val request = buildRequest(
            method = "POST",
            path = "/v1/machines/$machineId/exec",
            key = key,
            body = body,
        )
        return decode(ExecResult.serializer(), request, execClient(timeoutSeconds))
    }

    suspend fun ports(key: String, machineId: String): PublicPortList =
        get("/v1/machines/$machineId/ports", key, PublicPortList.serializer())

    suspend fun publishPort(
        key: String,
        machineId: String,
        port: Int,
        name: String? = null,
        access: String = "public",
    ): PublicPort {
        val body = buildJsonObject {
            put("port", port)
            name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            put("access", access)
        }.toString()
        return send(
            "POST",
            "/v1/machines/$machineId/ports",
            key,
            PublicPort.serializer(),
            body = body,
        )
    }

    suspend fun unpublishPort(key: String, machineId: String, port: Int) {
        sendUnit("DELETE", "/v1/machines/$machineId/ports/$port", key)
    }

    suspend fun desktop(key: String, machineId: String, action: String = "status"): Desktop {
        val body = buildJsonObject { put("action", action) }.toString()
        return send(
            "POST",
            "/v1/machines/$machineId/desktop",
            key,
            Desktop.serializer(),
            body = body,
        )
    }

    suspend fun desktopStream(
        key: String,
        machineId: String,
        viewOnly: Boolean = true,
        ttlSeconds: Int = 3600,
    ): DesktopStream {
        val body = buildJsonObject {
            put("viewOnly", viewOnly)
            put("ttlSeconds", ttlSeconds)
        }.toString()
        return send(
            "POST",
            "/v1/machines/$machineId/desktop/stream",
            key,
            DesktopStream.serializer(),
            body = body,
        )
    }

    suspend fun sshToken(key: String, machineId: String, name: String? = null): SSHToken {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            put("ttlSeconds", 604800)
        }.toString()
        return send(
            "POST",
            "/v1/machines/$machineId/ssh-tokens",
            key,
            SSHToken.serializer(),
            body = body,
        )
    }

    suspend fun snapshots(key: String): List<Snapshot> =
        get("/v1/snapshots", key, SnapshotList.serializer()).snapshots

    suspend fun createSnapshot(
        key: String,
        machineId: String,
        name: String,
        description: String? = null,
        rootOnly: Boolean = false,
    ): Snapshot {
        val body = buildJsonObject {
            put("name", name)
            description?.takeIf { it.isNotBlank() }?.let { put("description", it) }
            put("rootOnly", rootOnly)
        }.toString()
        return send(
            method = "POST",
            path = "/v1/machines/$machineId/snapshots",
            key = key,
            deserializer = Snapshot.serializer(),
            body = body,
            idempotencyKey = newIdempotencyKey(),
        )
    }

    suspend fun deleteSnapshot(key: String, snapshotId: String) {
        sendUnit(
            method = "DELETE",
            path = "/v1/snapshots/$snapshotId",
            key = key,
            idempotencyKey = newIdempotencyKey(),
            confirmDelete = snapshotId,
        )
    }

    suspend fun restore(key: String, machineId: String, snapshotId: String): Operation {
        val body = buildJsonObject { put("snapshotId", snapshotId) }.toString()
        return send(
            method = "POST",
            path = "/v1/machines/$machineId/restore",
            key = key,
            deserializer = Operation.serializer(),
            body = body,
            idempotencyKey = newIdempotencyKey(),
        )
    }

    suspend fun machineAction(key: String, machineId: String, action: String): Operation =
        send(
            method = "POST",
            path = "/v1/machines/$machineId/$action",
            key = key,
            deserializer = Operation.serializer(),
            idempotencyKey = newIdempotencyKey(),
        )

    suspend fun deleteMachine(key: String, machineId: String): Operation =
        send(
            method = "DELETE",
            path = "/v1/machines/$machineId",
            key = key,
            deserializer = Operation.serializer(),
            idempotencyKey = newIdempotencyKey(),
            confirmDelete = machineId,
        )

    suspend fun operation(key: String, operationId: String): Operation =
        get("/v1/operations/$operationId", key, Operation.serializer())

    private suspend fun <T> get(
        path: String,
        key: String,
        deserializer: DeserializationStrategy<T>,
    ): T = decode(
        deserializer,
        buildRequest(method = "GET", path = path, key = key),
    )

    private suspend fun <T> send(
        method: String,
        path: String,
        key: String,
        deserializer: DeserializationStrategy<T>,
        body: String? = null,
        idempotencyKey: String? = null,
        confirmDelete: String? = null,
    ): T = decode(
        deserializer,
        buildRequest(
            method = method,
            path = path,
            key = key,
            body = body,
            idempotencyKey = idempotencyKey,
            confirmDelete = confirmDelete,
        ),
    )

    private suspend fun sendUnit(
        method: String,
        path: String,
        key: String,
        body: String? = null,
        idempotencyKey: String? = null,
        confirmDelete: String? = null,
    ) {
        val request = buildRequest(
            method = method,
            path = path,
            key = key,
            body = body,
            idempotencyKey = idempotencyKey,
            confirmDelete = confirmDelete,
        )
        execute(request)
    }

    private fun buildRequest(
        method: String,
        path: String,
        key: String,
        body: String? = null,
        idempotencyKey: String? = null,
        confirmDelete: String? = null,
    ): Request {
        val builder = Request.Builder()
            .url(url(path))
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .apply {
                idempotencyKey?.let { header("Idempotency-Key", it) }
                confirmDelete?.let { header("X-Confirm-Delete", it) }
            }

        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post((body ?: "{}").toRequestBody(JSON))
            "PATCH" -> builder.patch((body ?: "{}").toRequestBody(JSON))
            "DELETE" -> builder.delete()
            else -> error("unsupported method $method")
        }
        return builder.build()
    }

    private suspend fun <T> decode(
        deserializer: DeserializationStrategy<T>,
        request: Request,
        httpClient: OkHttpClient = client,
    ): T = withContext(Dispatchers.IO) {
        json.decodeFromString(deserializer, execute(request, httpClient))
    }

    private fun execClient(timeoutSeconds: Int): OkHttpClient {
        val readTimeoutSeconds = timeoutSeconds.coerceAtLeast(1).toLong() + 30L
        return execClients.computeIfAbsent(readTimeoutSeconds) {
            client.newBuilder()
                .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
                .build()
        }
    }

    private suspend fun execute(request: Request, httpClient: OkHttpClient = client): String =
        suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use { res ->
                            val text = res.body?.string().orEmpty()
                            if (!res.isSuccessful) {
                                throw ApiException(parseError(text, res.code, res.message))
                            }
                            text
                        }
                    }
                    if (continuation.isActive) {
                        result.fold(
                            onSuccess = { continuation.resume(it) },
                            onFailure = { continuation.resumeWithException(it) },
                        )
                    }
                }
            })
        }

    private fun parseError(text: String, status: Int, message: String): ApiError =
        runCatching {
            json.decodeFromString(ErrorEnvelope.serializer(), text).error
        }.getOrElse {
            ApiError(
                code = "http_$status",
                message = message.ifBlank { "HTTP $status" },
                retryable = isRetryableHttpStatus(status),
            )
        }

    private fun url(path: String): String = baseUrl.trimEnd('/') + path

    private fun newIdempotencyKey(): String = UUID.randomUUID().toString()

    private companion object {
        const val USER_AGENT = "instabox-android/1.0"
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

class ApiException(val apiError: ApiError) : Exception("${apiError.code}: ${apiError.message}")

internal fun isRetryableHttpStatus(status: Int): Boolean =
    status == 408 || status == 425 || status == 429 || status >= 500
