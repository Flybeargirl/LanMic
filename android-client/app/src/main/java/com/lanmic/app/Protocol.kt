package com.lanmic.app

object Protocol {
    const val APP_VERSION = "v1.2.0"
    const val AUTHOR_CREDIT = "Developed by BiuBiu"
    const val SUPPORTED_OS = "Android 11–17 · Win 10/11 (x64)"
    const val REPO_URL = "https://github.com/Flybeargirl/LanMic"

    const val AUDIO_PORT = 19876
    const val DISCOVERY_PORT = 19877
    const val SAMPLE_RATE = 48000
    const val PCM_FRAME_BYTES = 960 // 480 samples * 2 bytes = 10ms
    const val HEADER_BYTES = 8

    const val MAGIC_0: Byte = 0x4C // 'L'
    const val MAGIC_1: Byte = 0x4D // 'M'
    const val PKT_AUDIO: Byte = 0x01
    const val PKT_PING: Byte = 0x02
    const val PKT_DISCONNECT: Byte = 0x03
    const val PKT_PONG: Byte = 0x04

    const val FLAG_MUTED: Byte = 0x01

    const val DISCOVER_REQ = "LANMIC_DISCOVER_V1"

    fun writeHeader(buf: ByteArray, type: Byte, seq: Int, flags: Byte = 0) {
        buf[0] = MAGIC_0
        buf[1] = MAGIC_1
        buf[2] = type
        buf[3] = flags
        buf[4] = (seq and 0xFF).toByte()
        buf[5] = ((seq ushr 8) and 0xFF).toByte()
        buf[6] = ((seq ushr 16) and 0xFF).toByte()
        buf[7] = ((seq ushr 24) and 0xFF).toByte()
    }
}
