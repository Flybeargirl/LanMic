package com.lanmic.app

import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

data class DiscoveredHost(
    val name: String,
    val ip: String,
    val port: Int = Protocol.AUDIO_PORT
)

object DiscoveryClient {
    fun scan(timeoutMs: Int = 1200): List<DiscoveredHost> {
        val results = linkedMapOf<String, DiscoveredHost>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 300
            }
            val payload = Protocol.DISCOVER_REQ.toByteArray(Charsets.UTF_8)
            val broadcastAddr = InetAddress.getByName("255.255.255.255")
            socket.send(DatagramPacket(payload, payload.size, broadcastAddr, Protocol.DISCOVERY_PORT))

            val deadline = System.currentTimeMillis() + timeoutMs
            val recvBuf = ByteArray(512)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val packet = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(packet)
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val json = JSONObject(text)
                    val ip = packet.address.hostAddress ?: continue
                    val name = json.optString("name", ip)
                    val port = json.optInt("port", Protocol.AUDIO_PORT)
                    results[ip] = DiscoveredHost(name = name, ip = ip, port = port)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        } finally {
            socket?.close()
        }
        return results.values.toList()
    }
}
