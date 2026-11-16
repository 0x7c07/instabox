package sh.instabox.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sh.instabox.app.data.Desktop
import sh.instabox.app.data.ErrorEnvelope
import sh.instabox.app.data.ExecResult
import sh.instabox.app.data.MachineList
import sh.instabox.app.data.Operation
import sh.instabox.app.data.PublicPortList
import sh.instabox.app.data.SnapshotList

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

    @Test
    fun `decodes public ports and exec results`() {
        val ports = json.decodeFromString(
            PublicPortList.serializer(),
            """
                {
                  "enabled": true,
                  "ports": [
                    {
                      "id": "pp_1",
                      "machineId": "m_1",
                      "port": 3000,
                      "name": "web",
                      "url": "https://3000-m-1.example.test",
                      "access": "private",
                      "token": "ibp_secret",
                      "tokenUrl": "https://3000-m-1.example.test/?_token=ibp_secret",
                      "createdAt": "2026-11-16T00:00:00Z"
                    }
                  ]
                }
            """.trimIndent(),
        )
        val exec = json.decodeFromString(
            ExecResult.serializer(),
            """
                {
                  "stdout": "hello\n",
                  "stderr": "",
                  "exitCode": 0,
                  "timedOut": false,
                  "truncated": false,
                  "oomKilled": false
                }
            """.trimIndent(),
        )

        assertEquals(3000, ports.ports.single().port)
        assertEquals("ibp_secret", ports.ports.single().token)
        assertEquals(0, exec.exitCode)
        assertEquals("hello\n", exec.stdout)
    }

    @Test
    fun `decodes snapshots and desktop state`() {
        val snapshots = json.decodeFromString(
            SnapshotList.serializer(),
            """
                {
                  "snapshots": [
                    {
                      "id": "sn_1",
                      "name": "before-upgrade",
                      "status": "pending",
                      "sourceMachineId": "m_1",
                      "rootSizeBytes": 21474836480,
                      "createdAt": "2026-11-16T00:00:00Z"
                    }
                  ]
                }
            """.trimIndent(),
        )
        val desktop = json.decodeFromString(
            Desktop.serializer(),
            """
                {
                  "kind": "x11",
                  "installed": true,
                  "installing": false,
                  "running": false,
                  "failed": false,
                  "agentPausable": true,
                  "hint": "send start"
                }
            """.trimIndent(),
        )

        assertEquals("pending", snapshots.snapshots.single().status)
        assertTrue(desktop.installed)
        assertFalse(desktop.running)
        assertEquals("send start", desktop.hint)
    }
}
