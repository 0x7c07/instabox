package dev.agentsanywhere.v3.core.lan

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Pure Kotlin models for Agents Anywhere v3 LAN / VPN Direct Mode & Strict 1-Hop Jump Relay
 * (`docs/v3/lan-mode-spec.md`).
 */
object LanConstants {
    const val PROTOCOL_VERSION: Int = 1
    const val DEFAULT_PORT: Int = 17420
    const val TUNNEL_PROOF_DOMAIN: String = "aa-lan-tunnel-v1\u0000"
    const val MDNS_SERVICE_TYPE: String = "_agents-anywhere._tcp."
    val mdnsServiceType: String
        get() = dev.agentsanywhere.v3.core.AppChannelConfig.current.normalizedLanServiceType
    const val DEFAULT_PROBE_TIMEOUT_MS: Long = 2_500L
    const val HAPPY_EYEBALLS_STAGGER_MS: Long = 250L
    const val MAX_PARALLEL_PROBES: Int = 8
    const val CLOCK_SKEW_PREAPPLY_THRESHOLD_MS: Long = 60_000L
}

enum class LanEndpointKind(val wire: String, val priority: Int, val labelZh: String) {
    CUSTOM("custom", 0, "自定义"),
    LAN("lan", 1, "局域网"),
    VPN("vpn", 2, "VPN"),
    MDNS("mdns", 3, "mDNS");

    companion object {
        fun fromWire(raw: String?): LanEndpointKind = when (raw?.trim()?.lowercase()) {
            "custom" -> CUSTOM
            "vpn" -> VPN
            "mdns" -> MDNS
            else -> LAN
        }
    }
}

@Serializable
data class LanEndpoint(
    val host: String,
    val port: Int,
    val kind: String = LanEndpointKind.LAN.wire,
    val label: String? = null,
    @SerialName("interface_name") val interfaceName: String? = null,
    val scheme: String = "http",
) {
    val endpointKind: LanEndpointKind get() = LanEndpointKind.fromWire(kind)
    val httpScheme: String get() = if (scheme.equals("https", ignoreCase = true)) "https" else "http"
    val wsScheme: String get() = if (httpScheme == "https") "wss" else "ws"
    val key: String get() = LanCrypto.formatEndpointKey(this)

    fun displayBadgeLabel(): String {
        val explicit = label?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return "$explicit · $key"
        val prefix = when (endpointKind) {
            LanEndpointKind.VPN -> "VPN"
            LanEndpointKind.LAN -> "局域网"
            LanEndpointKind.MDNS -> "mDNS"
            LanEndpointKind.CUSTOM -> "自定义"
        }
        return "$prefix · $key"
    }

    companion object {
        fun fromWire(host: String, port: Int, kind: String, label: String? = null, scheme: String = "http"): LanEndpoint =
            LanEndpoint(
                host = host.trim().removePrefix("[").removeSuffix("]"),
                port = port.coerceIn(1, 65535),
                kind = LanEndpointKind.fromWire(kind).wire,
                label = label,
                scheme = if (scheme.equals("https", ignoreCase = true)) "https" else "http",
            )
    }
}

@Serializable
data class LanHelloPayload(
    @SerialName("protocol_version") val protocolVersion: Int,
    @SerialName("device_id") val deviceId: String,
    @SerialName("cloud_device_id") val cloudDeviceId: String? = null,
    @SerialName("device_name") val deviceName: String = "",
    @SerialName("device_color") val deviceColor: String? = null,
    val platform: String = "",
    @SerialName("connector_version") val connectorVersion: String = "",
    @SerialName("e2e_public_key") val e2ePublicKey: String,
    val endpoints: List<LanEndpoint> = emptyList(),
    @SerialName("server_time_ms") val serverTimeMs: Long = 0L,
)

@Serializable
data class LanPairStartRequest(
    @SerialName("pairing_id") val pairingId: String,
    @SerialName("client_pub") val clientPub: String,
    @SerialName("client_label") val clientLabel: String,
    val platform: String = "android",
    val commit: String,
    @SerialName("pair_token") val pairToken: String? = null,
)

@Serializable
data class LanPairStartResponse(
    @SerialName("pairing_id") val pairingId: String = "",
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("e2e_public_key") val e2ePublicKey: String? = null,
    val status: String = "",
    @SerialName("expires_at") val expiresAt: String = "",
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class LanPairStatusRequest(
    @SerialName("pairing_id") val pairingId: String,
)

@Serializable
data class LanPairStatusResponse(
    @SerialName("pairing_id") val pairingId: String = "",
    @SerialName("device_id") val deviceId: String = "",
    val status: String = "",
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("d_pub") val dPub: String? = null,
    @SerialName("nonce_d") val nonceD: String? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class LanPairRevealRequest(
    @SerialName("pairing_id") val pairingId: String,
    @SerialName("nonce_c") val nonceC: String,
)

@Serializable
data class LanTunnelOpenRequest(
    @SerialName("client_pub") val clientPub: String,
    @SerialName("timestamp_ms") val timestampMs: Long,
    val nonce: String,
    val proof: String,
)

@Serializable
data class LanTunnelOpenResponse(
    @SerialName("tunnel_id") val tunnelId: String = "",
    val credential: String = "",
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("e2e_public_key") val e2ePublicKey: String = "",
    @SerialName("ws_path") val wsPath: String = "/mesh",
    @SerialName("expires_at") val expiresAt: String = "",
    val endpoints: List<LanEndpoint>? = null,
    val error: String? = null,
    val message: String? = null,
    @SerialName("server_time_ms") val serverTimeMs: Long? = null,
)

data class LanPairingUriPayload(
    val version: Int = 1,
    val deviceId: String,
    val e2ePublicKey: String,
    val port: Int,
    val endpoints: List<LanEndpoint>,
    val deviceName: String? = null,
    val deviceColor: String? = null,
    val pairToken: String? = null,
)

enum class LanPeerConnectionStatus(val wire: String) {
    ONLINE("online"),
    OFFLINE("offline"),
    CONNECTING("connecting"),
    REVOKED("revoked"),
    ERROR("error");

    companion object {
        fun fromWire(raw: String?): LanPeerConnectionStatus = when (raw?.trim()?.lowercase()) {
            "online" -> ONLINE
            "connecting" -> CONNECTING
            "revoked" -> REVOKED
            "error" -> ERROR
            else -> OFFLINE
        }
    }
}

/**
 * Persisted direct LAN / VPN peer paired with this installation (account-independent, stored in [SecureStore]).
 */
@Serializable
data class LanPeerRecord(
    @SerialName("peer_device_id") val peerDeviceId: String,
    @SerialName("cloud_device_id") val cloudDeviceId: String? = null,
    val name: String,
    @SerialName("device_color") val deviceColor: String? = null,
    val platform: String? = null,
    @SerialName("e2e_public_key") val e2ePublicKey: String,
    val endpoints: List<LanEndpoint> = emptyList(),
    @SerialName("last_good_endpoint") val lastGoodEndpoint: String? = null,
    @SerialName("pinned_endpoint") val pinnedEndpoint: String? = null,
    @SerialName("added_at") val addedAt: String = "",
    @SerialName("last_connected_at") val lastConnectedAt: String? = null,
)

data class LanPeerRuntimeState(
    val status: LanPeerConnectionStatus = LanPeerConnectionStatus.OFFLINE,
    val activeEndpoint: LanEndpoint? = null,
    val latencyMs: Long? = null,
    val lastError: String? = null,
    val relayEnabled: Boolean = false,
)

