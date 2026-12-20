package sh.instabox.app.ui

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AaConversationReducerTest {
    @Test
    fun `reduces snapshot and upserts into timeline`() {
        val reducer = AaConversationReducer()
        reducer.apply(
            Json.parseToJsonElement(
                """
                {
                  "type": "snapshot",
                  "snapshot": {
                    "session": {
                      "id": "sess_1",
                      "agent": {"id": "claude", "title": "Claude"},
                      "title": "Fix the build",
                      "status": "running",
                      "created_at": "2026-01-01T00:00:00Z",
                      "updated_at": "2026-01-01T00:00:00Z"
                    },
                    "load": {"state": "ready"},
                    "epoch": "epoch_1",
                    "has_more": false,
                    "queued": [],
                    "interactions": [],
                    "slots": [],
                    "turns": [
                      {
                        "id": "turn_1",
                        "seq": 1,
                        "status": "running",
                        "items": [
                          {
                            "id": "item_user",
                            "seq": 1,
                            "type": "user",
                            "parts": [{"type": "text", "text": "hello"}]
                          },
                          {
                            "id": "item_msg",
                            "seq": 2,
                            "type": "message",
                            "parts": [{"type": "text", "text": "working on it"}]
                          }
                        ]
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val state = reducer.toUi()
        assertEquals("Fix the build", state.session?.title)
        assertEquals("ready", state.loadState)
        assertEquals(1, state.turns.size)
        assertEquals(2, state.turns[0].items.size)
        assertEquals("hello", state.turns[0].items[0].parts.single().text)
        assertEquals("working on it", state.turns[0].items[1].parts.single().text)

        reducer.apply(
            Json.parseToJsonElement(
                """
                {
                  "type": "item_upsert",
                  "epoch": "epoch_1",
                  "turn_id": "turn_1",
                  "item": {
                    "id": "item_tool",
                    "seq": 3,
                    "type": "tool",
                    "title": "Run tests",
                    "kind": "execute",
                    "status": "completed",
                    "output": {"text": "BUILD SUCCESSFUL"}
                  }
                }
                """.trimIndent(),
            ),
        )
        reducer.apply(
            Json.parseToJsonElement(
                """
                {
                  "type": "turn_upsert",
                  "epoch": "epoch_1",
                  "turn": {
                    "id": "turn_1",
                    "seq": 1,
                    "status": "completed",
                    "items": [
                      {
                        "id": "item_user",
                        "seq": 1,
                        "type": "user",
                        "parts": [{"type": "text", "text": "hello"}]
                      },
                      {
                        "id": "item_msg",
                        "seq": 2,
                        "type": "message",
                        "parts": [{"type": "text", "text": "done"}]
                      },
                      {
                        "id": "item_tool",
                        "seq": 3,
                        "type": "tool",
                        "title": "Run tests",
                        "kind": "execute",
                        "status": "completed",
                        "output": {"text": "BUILD SUCCESSFUL"}
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        reducer.apply(
            Json.parseToJsonElement(
                """
                {
                  "type": "interactions_upsert",
                  "interactions": [
                    {
                      "id": "int_1",
                      "role": "permission",
                      "blocking": true,
                      "title": "Allow command?",
                      "created_at": "2026-01-01T00:00:01Z",
                      "actions": [
                        {"id": "allow", "kind": "button", "label": "Allow"}
                      ]
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val updated = reducer.toUi()
        assertEquals("completed", updated.turns[0].status)
        assertEquals(3, updated.turns[0].items.size)
        assertEquals("BUILD SUCCESSFUL", updated.turns[0].items[2].output)
        assertEquals(1, updated.interactions.size)
        assertEquals("Allow command?", updated.interactions[0].title)
        assertFalse(reducer.sessionDeleted)

        reducer.apply(Json.parseToJsonElement("""{"type":"session_deleted","session_id":"sess_1"}"""))
        assertTrue(reducer.sessionDeleted)
    }
}
