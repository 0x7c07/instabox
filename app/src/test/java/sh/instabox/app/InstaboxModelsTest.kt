package sh.instabox.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sh.instabox.app.data.ErrorEnvelope
import sh.instabox.app.data.MachineList
import sh.instabox.app.data.Operation

class InstaboxModelsTest {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    @Test
    fun `decodes a machine list with unknown fields`() {
        val payload = """
            {
              "machines": [
                {
                  "id": "m_123",
                  "name": "box-dev",
                  "state": "running",
                  "desiredState": "running",
                  "spec": {"vcpus": 4, "memMiB": 8192},
                  "runtime": {"ready": true},
                  "autoSuspendAfterSeconds": 1800,
                  "unknownServerField": "ignored"
                }
              ],
              "nextCursor": null
            }
        """.trimIndent()

        val machines = json.decodeFromString(MachineList.serializer(), payload).machines

        assertEquals(1, machines.size)
        assertEquals("m_123", machines.single().id)
        assertEquals("running", machines.single().state)
        assertTrue(machines.single().runtime?.ready == true)
    }

    @Test
    fun `only terminal operation states are done`() {
        assertFalse(Operation(id = "op_1", state = "queued").isDone)
        assertFalse(Operation(id = "op_1", state = "running").isDone)
        assertTrue(Operation(id = "op_1", state = "succeeded").isDone)
        assertTrue(Operation(id = "op_1", state = "failed").isDone)
    }

    @Test
    fun `decodes the API error envelope`() {
        val payload = """
            {
              "error": {
                "code": "invalid_key",
                "message": "no such key",
                "retryable": false,
                "operationId": null
              }
            }
        """.trimIndent()

        val error = json.decodeFromString(ErrorEnvelope.serializer(), payload).error

        assertEquals("invalid_key", error.code)
        assertFalse(error.retryable)
    }
}
