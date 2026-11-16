package sh.instabox.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

class InstaboxApi(
    private val baseUrl: String = "https://api.instabox.sh",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    suspend fun me(key: String): Me =
        json.decodeFromString(Me.serializer(), get("/v1/me", key))

    suspend fun machines(key: String): List<Machine> =
        json.decodeFromString(
            MachineList.serializer(),
            get("/v1/machines?limit=100", key),
        ).machines

    suspend fun machine(key: String, machineId: String): Machine =
        json.decodeFromString(
            Machine.serializer(),
            get("/v1/machines/$machineId", key),
        )

    suspend fun templates(key: String): List<Template> =
        json.decodeFromString(
            TemplateList.serializer(),
            get("/v1/templates", key),
        ).templates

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
        return json.decodeFromString(
            Operation.serializer(),
            send(
                method = "POST",
                path = "/v1/machines",
                key = key,
                body = body,
                idempotencyKey = newIdempotencyKey(),
            ),
        )
    }

    suspend fun exec(
        key: String,
        machineId: String,
        cmd: String,
        cwd: String? = null,
        timeoutSeconds: Int = 120,
    ): ExecResult = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("cmd", cmd)
            cwd?.takeIf { it.isNotBlank() }?.let { put("cwd", it) }
            put("timeoutSeconds", timeoutSeconds)
        }.toString()
        val request = Request.Builder()
            .url(url("/v1/machines/$machineId/exec"))
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(body.toRequestBody(JSON))
            .build()
        val execClient = client.newBuilder()
            .readTimeout(timeoutSeconds + 30L, TimeUnit.SECONDS)
            .build()
        json.decodeFromString(
            ExecResult.serializer(),
            execute(request, execClient),
        )
    }

    suspend fun ports(key: String, machineId: String): PublicPortList =
        json.decodeFromString(
            PublicPortList.serializer(),
            get("/v1/machines/$machineId/ports", key),
        )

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
        return json.decodeFromString(
            PublicPort.serializer(),
            send("POST", "/v1/machines/$machineId/ports", key, body),
        )
    }

    suspend fun unpublishPort(key: String, machineId: String, port: Int) {
        send("DELETE", "/v1/machines/$machineId/ports/$port", key)
    }

    suspend fun desktop(key: String, machineId: String, action: String = "status"): Desktop {
        val body = buildJsonObject { put("action", action) }.toString()
        return json.decodeFromString(
            Desktop.serializer(),
            send("POST", "/v1/machines/$machineId/desktop", key, body),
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
        return json.decodeFromString(
            DesktopStream.serializer(),
            send("POST", "/v1/machines/$machineId/desktop/stream", key, body),
        )
    }

    suspend fun sshToken(key: String, machineId: String, name: String? = null): SSHToken {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            put("ttlSeconds", 604800)
        }.toString()
        return json.decodeFromString(
            SSHToken.serializer(),
            send("POST", "/v1/machines/$machineId/ssh-tokens", key, body),
        )
    }

    suspend fun snapshots(key: String): List<Snapshot> =
        json.decodeFromString(
            SnapshotList.serializer(),
            get("/v1/snapshots", key),
        ).snapshots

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
        return json.decodeFromString(
            Snapshot.serializer(),
            send(
                method = "POST",
                path = "/v1/machines/$machineId/snapshots",
                key = key,
                body = body,
                idempotencyKey = newIdempotencyKey(),
            ),
        )
    }

    suspend fun deleteSnapshot(key: String, snapshotId: String) {
        send(
            method = "DELETE",
            path = "/v1/snapshots/$snapshotId",
            key = key,
            idempotencyKey = newIdempotencyKey(),
            confirmDelete = snapshotId,
        )
    }

    suspend fun restore(key: String, machineId: String, snapshotId: String): Operation {
        val body = buildJsonObject { put("snapshotId", snapshotId) }.toString()
        return json.decodeFromString(
            Operation.serializer(),
            send(
                method = "POST",
                path = "/v1/machines/$machineId/restore",
                key = key,
                body = body,
                idempotencyKey = newIdempotencyKey(),
            ),
        )
    }

    suspend fun machineAction(key: String, machineId: String, action: String): Operation =
        json.decodeFromString(
            Operation.serializer(),
            send(
                method = "POST",
                path = "/v1/machines/$machineId/$action",
                key = key,
                idempotencyKey = newIdempotencyKey(),
            ),
        )

    suspend fun deleteMachine(key: String, machineId: String): Operation =
        json.decodeFromString(
            Operation.serializer(),
            send(
                method = "DELETE",
                path = "/v1/machines/$machineId",
                key = key,
                idempotencyKey = newIdempotencyKey(),
                confirmDelete = machineId,
            ),
        )

    suspend fun operation(key: String, operationId: String): Operation =
        json.decodeFromString(
            Operation.serializer(),
            get("/v1/operations/$operationId", key),
        )

    private suspend fun get(path: String, key: String): String = withContext(Dispatchers.IO) {
        execute(
            Request.Builder()
                .url(url(path))
                .header("Authorization", "Bearer $key")
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build(),
        )
    }

    private suspend fun send(
        method: String,
        path: String,
        key: String,
        body: String? = null,
        idempotencyKey: String? = null,
        confirmDelete: String? = null,
    ): String = withContext(Dispatchers.IO) {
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
            "POST" -> builder.post((body ?: "{}").toRequestBody(JSON))
            "PATCH" -> builder.patch((body ?: "{}").toRequestBody(JSON))
            "DELETE" -> builder.delete()
            else -> error("unsupported method $method")
        }
        execute(builder.build())
    }

    private fun execute(request: Request, httpClient: OkHttpClient = client): String =
        httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ApiException(parseError(text, response.code, response.message))
            }
            text
        }

    private fun parseError(text: String, status: Int, message: String): ApiError =
        runCatching {
            json.decodeFromString(ErrorEnvelope.serializer(), text).error
        }.getOrElse {
            ApiError(
                code = "http_$status",
                message = message.ifBlank { "HTTP $status" },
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
