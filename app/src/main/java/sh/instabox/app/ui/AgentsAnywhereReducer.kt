package sh.instabox.app.ui

import androidx.compose.runtime.Immutable
import dev.agentsanywhere.v3.core.AAJson
import dev.agentsanywhere.v3.core.asObj
import dev.agentsanywhere.v3.core.int
import dev.agentsanywhere.v3.core.str
import dev.agentsanywhere.v3.core.aap.AapContentPart
import dev.agentsanywhere.v3.core.aap.AapInteraction
import dev.agentsanywhere.v3.core.aap.AapLoadState
import dev.agentsanywhere.v3.core.aap.AapQueuedMessage
import dev.agentsanywhere.v3.core.aap.AapSelection
import dev.agentsanywhere.v3.core.aap.AapSession
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Immutable
data class AaTimelineItemUi(
    val id: String,
    val seq: Int,
    val type: String,
    val parts: List<AapContentPart> = emptyList(),
    val text: String? = null,
    val title: String? = null,
    val detail: String? = null,
    val kind: String? = null,
    val status: String? = null,
    val input: String? = null,
    val output: String? = null,
    val slotId: String? = null,
)

@Immutable
data class AaTurnUi(
    val id: String,
    val seq: Int,
    val status: String,
    val items: List<AaTimelineItemUi>,
)

@Immutable
data class AaConversationUi(
    val session: AapSession? = null,
    val loadState: String = "loading",
    val loadError: String? = null,
    val turns: List<AaTurnUi> = emptyList(),
    val interactions: List<AapInteraction> = emptyList(),
    val queued: List<AapQueuedMessage> = emptyList(),
    val sending: Boolean = false,
    val error: String? = null,
) {
    val running: Boolean get() = session?.status == "running"
}

/** Incrementally reduces raw AAP `sessions.watch` JSON events into immutable UI state. */
class AaConversationReducer(initialSession: AapSession? = null) {
    private var session: AapSession? = initialSession
    private var load: AapLoadState? = null
    private var interactions: List<AapInteraction> = emptyList()
    private var queued: List<AapQueuedMessage> = emptyList()
    private val turns = LinkedHashMap<String, AaTurnUi>()
    var sessionDeleted: Boolean = false
        private set

    fun apply(raw: JsonElement) {
        val obj = raw.asObj ?: return
        when (obj["type"].str) {
            "snapshot" -> applySnapshot(obj["snapshot"].asObj)
            "session_upsert" -> obj["session"]?.let { el ->
                runCatching { AAJson.decodeFromJsonElement(AapSession.serializer(), el) }
                    .onSuccess { session = it }
            }
            "session_deleted" -> sessionDeleted = true
            "load_upsert" -> obj["load"]?.let { el ->
                runCatching { AAJson.decodeFromJsonElement(AapLoadState.serializer(), el) }
                    .onSuccess { load = it }
            }
            "queued_upsert" -> decodeList(obj["queued"], AapQueuedMessage.serializer())?.let { queued = it }
            "interactions_upsert" -> decodeList(obj["interactions"], AapInteraction.serializer())?.let {
                interactions = it
            }
            "turn_upsert" -> parseTurn(obj["turn"].asObj)?.let { turn -> turns[turn.id] = turn }
            "item_upsert" -> applyItemUpsert(obj)
            else -> Unit
        }
    }

    fun updateSelections(selections: List<AapSelection>) {
        session = session?.copy(selections = selections)
    }

    fun toUi(): AaConversationUi = AaConversationUi(
        session = session,
        loadState = load?.state ?: "loading",
        loadError = load?.error?.message,
        turns = turns.values.sortedBy { it.seq },
        interactions = interactions,
        queued = queued,
    )

    private fun applySnapshot(snapshot: JsonObject?) {
        if (snapshot == null) return
        session = snapshot["session"]?.let { el ->
            runCatching { AAJson.decodeFromJsonElement(AapSession.serializer(), el) }.getOrNull()
        } ?: session
        load = snapshot["load"]?.let { el ->
            runCatching { AAJson.decodeFromJsonElement(AapLoadState.serializer(), el) }.getOrNull()
        }
        queued = decodeList(snapshot["queued"], AapQueuedMessage.serializer()).orEmpty()
        interactions = decodeList(snapshot["interactions"], AapInteraction.serializer()).orEmpty()
        turns.clear()
        val rawTurns = snapshot["turns"] as? JsonArray ?: return
        for (el in rawTurns) {
            parseTurn(el.asObj)?.let { turn -> turns[turn.id] = turn }
        }
    }

    private fun applyItemUpsert(obj: JsonObject) {
        val turnId = obj["turn_id"].str ?: return
        val item = parseItem(obj["item"].asObj) ?: return
        val existing = turns[turnId]
        val nextItems = (existing?.items.orEmpty().filterNot { it.id == item.id } + item).sortedBy { it.seq }
        turns[turnId] = if (existing != null) {
            existing.copy(items = nextItems)
        } else {
            AaTurnUi(id = turnId, seq = item.seq, status = "running", items = nextItems)
        }
    }

    private fun parseTurn(obj: JsonObject?): AaTurnUi? {
        if (obj == null) return null
        val id = obj["id"].str ?: return null
        val items = (obj["items"] as? JsonArray)
            .orEmpty()
            .mapNotNull { parseItem(it.asObj) }
            .sortedBy { it.seq }
        return AaTurnUi(
            id = id,
            seq = obj["seq"].int ?: 0,
            status = obj["status"].str ?: "",
            items = items,
        )
    }

    private fun parseItem(obj: JsonObject?): AaTimelineItemUi? {
        if (obj == null) return null
        val id = obj["id"].str ?: return null
        val type = obj["type"].str ?: "unknown"
        val parts = when (type) {
            "user", "message" -> decodeList(obj["parts"], AapContentPart.serializer()).orEmpty()
            else -> emptyList()
        }
        return AaTimelineItemUi(
            id = id,
            seq = obj["seq"].int ?: 0,
            type = type,
            parts = parts,
            text = obj["text"].str,
            title = obj["title"].str,
            detail = obj["detail"].str,
            kind = obj["kind"].str,
            status = obj["status"].str,
            input = obj["input"]?.let(::prettyJson),
            output = obj["output"]?.let(::prettyJson),
            slotId = obj["slot_id"].str,
        )
    }

    private fun <T> decodeList(element: JsonElement?, serializer: kotlinx.serialization.KSerializer<T>): List<T>? {
        if (element == null) return null
        return runCatching {
            AAJson.decodeFromJsonElement(ListSerializer(serializer), element)
        }.getOrNull()
    }

    private fun prettyJson(element: JsonElement): String {
        val raw = when (element) {
            is JsonPrimitive -> if (element.isString) element.content else element.toString()
            is JsonObject -> element["text"].str ?: element["output"].str ?: element.toString()
            else -> element.toString()
        }
        return if (raw.length > MAX_TOOL_TEXT) raw.take(MAX_TOOL_TEXT) + "…" else raw
    }

    private companion object {
        const val MAX_TOOL_TEXT = 4_000
    }
}
