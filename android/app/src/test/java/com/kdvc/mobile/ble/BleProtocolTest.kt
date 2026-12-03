package com.kdvc.mobile.ble

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BleProtocolTest {

    // Shared with server/src/utils/beacon-token.spec.ts — keep both in sync.
    private val secret = ByteArray(16) { it.toByte() }
    private val vectorSlot = 1000L
    private val vectorToken = "41a4f5563311"
    private val vectorCode = "329750"

    @Test
    fun `token and code match the server test vector`() {
        val token = BleProtocol.token(secret, vectorSlot)
        assertThat(BeaconFrame(1, token).tokenHex).isEqualTo(vectorToken)
        assertThat(BleProtocol.code(token)).isEqualTo(vectorCode)
    }

    @Test
    fun `frame round trips and fits a legacy advertisement`() {
        val token = BleProtocol.token(secret, vectorSlot)
        val payload = BleProtocol.encode(Int.MAX_VALUE, token)
        // 31-byte legacy PDU: 2 (length+type) + 16 (UUID) + frame.
        assertThat(2 + 16 + payload.size).isAtMost(31)

        val frame = BleProtocol.decode(payload)
        assertThat(frame).isEqualTo(BeaconFrame(Int.MAX_VALUE, token))
    }

    @Test
    fun `rejects other versions and short payloads`() {
        val payload = BleProtocol.encode(42, ByteArray(BleProtocol.TOKEN_BYTES))
        payload[0] = 0x01
        assertThat(BleProtocol.decode(payload)).isNull()
        assertThat(BleProtocol.decode(byteArrayOf(BleProtocol.VERSION, 1, 2))).isNull()
        assertThat(BleProtocol.decode(null)).isNull()
    }

    @Test
    fun `token changes every slot`() {
        val a = BleProtocol.token(secret, vectorSlot)
        val b = BleProtocol.token(secret, vectorSlot + 1)
        assertThat(a).isNotEqualTo(b)
    }

    @Test
    fun `slot math matches 30 second windows`() {
        val start = vectorSlot * 30_000
        assertThat(BleProtocol.slotAt(start)).isEqualTo(vectorSlot)
        assertThat(BleProtocol.slotAt(start + 29_999)).isEqualTo(vectorSlot)
        assertThat(BleProtocol.millisUntilNextSlot(start + 10_000)).isEqualTo(20_000)
    }

    @Test
    fun `codes are always six digits`() {
        repeat(200) { slot ->
            assertThat(BleProtocol.code(BleProtocol.token(secret, slot.toLong()))).matches("\\d{6}")
        }
    }
}
