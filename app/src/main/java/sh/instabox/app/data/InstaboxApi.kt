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

    suspend fun createMachine(key: String, name: String?, templateId: String?): Operation {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            templateId?.let { put("templateId", it) }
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

    private fun execute(request: Request): String =
        client.newCall(request).execute().use { response ->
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
