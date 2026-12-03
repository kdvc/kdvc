package com.kdvc.mobile.ble

import java.nio.ByteBuffer
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * KDVC beacon protocol v2. Every BLE constant lives here.
 *
 * The teacher's phone sends a non-connectable advertisement whose service data
 * (under [SERVICE_UUID]) is `version(1) | beaconId(4, big-endian) | token(6)`.
 * `token = HMAC-SHA256(secret, slot)[0..6]`, where `slot = epochSeconds / SLOT_SECONDS`.
 * The server holds the secret and checks the token, so a copied class id is useless
 * outside the room. Must match server/src/utils/beacon-token.ts.
 */
object BleProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("6b647663-0002-4b44-9643-6b6476630002")

    const val VERSION: Byte = 0x02
    const val SLOT_SECONDS = 30L
    const val TOKEN_BYTES = 6
    const val FRAME_BYTES = 1 + 4 + TOKEN_BYTES

    fun slotAt(epochMillis: Long): Long = epochMillis / 1000 / SLOT_SECONDS

    /** Millis until the next slot starts, used to schedule token rotation. */
    fun millisUntilNextSlot(epochMillis: Long): Long =
        SLOT_SECONDS * 1000 - epochMillis % (SLOT_SECONDS * 1000)

    fun token(secret: ByteArray, slot: Long): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret, "HmacSHA256"))
        val message = ByteBuffer.allocate(8).putLong(slot).array()
        return mac.doFinal(message).copyOf(TOKEN_BYTES)
    }

    /** Six-digit fallback code for students whose phones can't hear the beacon. */
    fun code(token: ByteArray): String {
        val value = ByteBuffer.wrap(token, 0, 4).int.toLong() and 0xFFFFFFFFL
        return (value % 1_000_000).toString().padStart(6, '0')
    }

    fun encode(beaconId: Int, token: ByteArray): ByteArray {
        require(token.size == TOKEN_BYTES) { "token must be $TOKEN_BYTES bytes" }
        return ByteBuffer.allocate(FRAME_BYTES)
            .put(VERSION)
            .putInt(beaconId)
            .put(token)
            .array()
    }

    fun decode(serviceData: ByteArray?): BeaconFrame? {
        if (serviceData == null || serviceData.size < FRAME_BYTES) return null
        if (serviceData[0] != VERSION) return null
        val buffer = ByteBuffer.wrap(serviceData)
        buffer.get()
        val beaconId = buffer.int
        val token = ByteArray(TOKEN_BYTES).also { buffer.get(it) }
        return BeaconFrame(beaconId, token)
    }
}

class BeaconFrame(val beaconId: Int, val token: ByteArray) {
    val tokenHex: String get() = token.joinToString("") { "%02x".format(it) }

    override fun equals(other: Any?): Boolean =
        other is BeaconFrame && other.beaconId == beaconId && other.token.contentEquals(token)

    override fun hashCode(): Int = 31 * beaconId + token.contentHashCode()
}
