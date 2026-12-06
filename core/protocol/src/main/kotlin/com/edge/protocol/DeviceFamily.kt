package com.edge.protocol

/** Which checksum guards the frame header for a given device family. */
enum class HeaderCRCKind {
    /** CRC8 (poly 0x07) over the two declared-length bytes — Whoop 4.0. */
    CRC8,

    /** CRC16-Modbus (poly 0xA001, init 0xFFFF, reflected) over the header prefix — Whoop 5.0. */
    CRC16_MODBUS,
}

/**
 * Which WHOOP hardware generation a connection / capture belongs to.
 */
enum class DeviceFamily {
    WHOOP4,
    WHOOP5;

    val headerCRCKind: HeaderCRCKind
        get() = when (this) {
            WHOOP4 -> HeaderCRCKind.CRC8
            WHOOP5 -> HeaderCRCKind.CRC16_MODBUS
        }

    val serviceUuidString: String
        get() = when (this) {
            WHOOP4 -> "61080001-8d6d-82b8-614a-1c8cb0f8dcc6"
            WHOOP5 -> "fd4b0001-cce1-4033-93ce-002d5875f58a"
        }

    val characteristicUuidStrings: List<String>
        get() = when (this) {
            WHOOP4 -> listOf(
                "61080002-8d6d-82b8-614a-1c8cb0f8dcc6",
                "61080003-8d6d-82b8-614a-1c8cb0f8dcc6",
                "61080004-8d6d-82b8-614a-1c8cb0f8dcc6",
                "61080005-8d6d-82b8-614a-1c8cb0f8dcc6",
            )
            WHOOP5 -> listOf(
                "fd4b0002-cce1-4033-93ce-002d5875f58a",
                "fd4b0003-cce1-4033-93ce-002d5875f58a",
                "fd4b0004-cce1-4033-93ce-002d5875f58a",
                "fd4b0005-cce1-4033-93ce-002d5875f58a",
                "fd4b0007-cce1-4033-93ce-002d5875f58a",
            )
        }

    val commandCharacteristicUuidString: String
        get() = when (this) {
            WHOOP4 -> "61080002-8d6d-82b8-614a-1c8cb0f8dcc6"
            WHOOP5 -> "fd4b0002-cce1-4033-93ce-002d5875f58a"
        }

    val clientHello: ByteArray?
        get() = when (this) {
            WHOOP4 -> null
            WHOOP5 -> WHOOP5_CLIENT_HELLO.copyOf()
        }

    companion object {
        val WHOOP5_CLIENT_HELLO: ByteArray = byteArrayOf(
            0xAA.toByte(), 0x01, 0x08, 0x00, 0x00, 0x01, 0xE6.toByte(), 0x71,
            0x23, 0x01, 0x91.toByte(), 0x01, 0x36, 0x3E, 0x5C, 0x8D.toByte(),
        )
    }
}

object PuffinPacketType {
    const val PUFFIN_COMMAND_RESPONSE: Int = 38
    const val PUFFIN_METADATA: Int = 56
}
