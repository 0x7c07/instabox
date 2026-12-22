package dev.agentsanywhere.v3.core.security

enum class PairingErrorCode(val wire: String) {
    E2E_NOT_PAIRED("e2e_not_paired"),
    E2E_REQUIRED_LOCALLY("e2e_required_locally"),
    DEVICE_PUB_MISMATCH("device_pub_mismatch"),
    E2E_HANDSHAKE_FAILED("e2e_handshake_failed"),
    TUNNEL_REVOKED("tunnel_revoked"),
    PAIRING_RATE_LIMITED("pairing_rate_limited"),
    PAIRING_IN_PROGRESS("pairing_in_progress"),
    PAIRING_EXPIRED("pairing_expired"),
    PAIRING_REJECTED("pairing_rejected"),
    PAIRING_INVALIDATED("pairing_invalidated"),
    DEVICE_OFFLINE("device_offline"),
    INVALID_PAIRING_CODE("invalid_pairing_code");

    /** True when background reconnect/watch loops MUST stop immediately instead of retrying with backoff. */
    val stopsReconnectLoop: Boolean
        get() = this == TUNNEL_REVOKED || this == E2E_NOT_PAIRED || this == E2E_REQUIRED_LOCALLY
}

class PairingException(
    val code: PairingErrorCode,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

data class SasPairingChallenge(
    val pairingId: String,
    val deviceId: String,
    val devicePub: String,
    val sasCode: String,
    val fingerprint: String,
    val expiresAt: String,
)
