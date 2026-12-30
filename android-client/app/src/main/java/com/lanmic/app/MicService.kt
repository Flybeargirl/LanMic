package com.lanmic.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

class MicService : Service() {
    companion object {
        const val EXTRA_IP = "target_ip"
        const val EXTRA_HOST = "target_host"
        const val PREF_AEC_ENABLED = "aec_enabled"
        const val PREF_GATE_LEVEL = "gate_level" // 0=关闭(默认), 1=轻度, 2=强力

        val isRunning = AtomicBoolean(false)
        val isMuted = AtomicBoolean(false)
        @Volatile var currentLevel: Float = 0f
        @Volatile var activeIp: String = ""
        @Volatile var startedElapsedMs: Long = 0L
        @Volatile var lastPongElapsedMs: Long = 0L
        @Volatile var gateLevel: Int = 0

        /** 判断电脑服务端当前是否在线（收到 4.5 秒内的 PONG 心跳回执） */
        fun isPcOnline(): Boolean {
            if (!isRunning.get()) return false
            val last = lastPongElapsedMs
            if (last == 0L) return false
            return (SystemClock.elapsedRealtime() - last) < 4500L
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var workerThread: Thread? = null
    private var pongThread: Thread? = null
    private var activeSocket: DatagramSocket? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences("lanmic", MODE_PRIVATE)
        val ip = intent?.getStringExtra(EXTRA_IP) ?: prefs.getString("ip", "") ?: ""
        val host = intent?.getStringExtra(EXTRA_HOST) ?: prefs.getString("host", ip) ?: ip
        if (ip.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (isRunning.getAndSet(true)) return START_STICKY
        activeIp = ip
        isMuted.set(false)
        gateLevel = prefs.getInt(PREF_GATE_LEVEL, 0)
        val aecEnabled = prefs.getBoolean(PREF_AEC_ENABLED, false)
        startedElapsedMs = SystemClock.elapsedRealtime()
        lastPongElapsedMs = 0L

        createNotificationChannel()
        val openAppIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = Notification.Builder(this, "lanmic_stream")
            .setContentTitle("LanMic 运行中")
            .setContentText("已连接至 $host ($ip)")
            .setSmallIcon(R.drawable.ic_mic_tile)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LanMic::AudioWakeLock").apply {
            acquire()
        }

        val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiLock = wm.createWifiLock(lockMode, "LanMic::WifiLock").apply { acquire() }

        workerThread = Thread { streamLoop(ip, aecEnabled) }.apply {
            priority = Thread.MAX_PRIORITY
            start()
        }

        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun streamLoop(ip: String, aecEnabled: Boolean) {
        val minBuf = AudioRecord.getMinBufferSize(
            Protocol.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val audioSource = if (aecEnabled) {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        } else {
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        }
        val recorder = AudioRecord(
            audioSource,
            Protocol.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf, 4096)
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            isRunning.set(false)
            stopSelf()
            return
        }

        // 仅当用户手动开启“外放通话回声消除”时调用系统硬件 DSP（默认关闭，零额外开销）
        var aec: AcousticEchoCanceler? = null
        var ns: NoiseSuppressor? = null
        if (aecEnabled) {
            try {
                if (AcousticEchoCanceler.isAvailable()) {
                    aec = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
                }
                if (NoiseSuppressor.isAvailable()) {
                    ns = NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
                }
            } catch (_: Exception) {
            }
        }

        val socket = DatagramSocket()
        activeSocket = socket
        val address = InetAddress.getByName(ip)

        // 启动轻量 PONG 心跳接收线程（零轮询开销，仅阻塞等待 8 字节回执）
        pongThread = Thread {
            val pongBuf = ByteArray(32)
            while (isRunning.get() && !socket.isClosed) {
                try {
                    val pkt = DatagramPacket(pongBuf, pongBuf.size)
                    socket.receive(pkt)
                    if (pkt.length >= Protocol.HEADER_BYTES
                        && pongBuf[0] == Protocol.MAGIC_0
                        && pongBuf[1] == Protocol.MAGIC_1
                        && pongBuf[2] == Protocol.PKT_PONG
                    ) {
                        lastPongElapsedMs = SystemClock.elapsedRealtime()
                    }
                } catch (_: Exception) {
                    if (!isRunning.get() || socket.isClosed) break
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        val packetBuf = ByteArray(Protocol.HEADER_BYTES + Protocol.PCM_FRAME_BYTES)
        val pingBuf = ByteArray(Protocol.HEADER_BYTES)
        var seq = 1
        var lastPingMs = 0L
        var gateHoldFrames = 0

        try {
            recorder.startRecording()
            while (isRunning.get()) {
                val now = SystemClock.elapsedRealtime()
                val muted = isMuted.get()

                // 每 1000ms 发送 8 字节心跳包，兼顾静音保活与电脑在线检测
                if (now - lastPingMs >= 1000L) {
                    lastPingMs = now
                    val flag: Byte = if (muted) Protocol.FLAG_MUTED else 0
                    Protocol.writeHeader(pingBuf, Protocol.PKT_PING, seq, flag)
                    try {
                        socket.send(DatagramPacket(pingBuf, pingBuf.size, address, Protocol.AUDIO_PORT))
                    } catch (_: Exception) {
                    }
                }

                val read = recorder.read(packetBuf, Protocol.HEADER_BYTES, Protocol.PCM_FRAME_BYTES)
                if (read > 0) {
                    if (muted) {
                        currentLevel = 0f
                        gateHoldFrames = 0
                        continue
                    }

                    val rms = computeRmsLevel(packetBuf, Protocol.HEADER_BYTES, read)

                    // 可选轻量级近场声学门控（默认 0=关闭，完全透传原声）
                    val curGate = gateLevel
                    val shouldTransmit = if (curGate == 0) {
                        true
                    } else {
                        val threshold = if (curGate == 1) 0.014f else 0.035f
                        if (rms >= threshold) {
                            gateHoldFrames = 26 // 260ms 尾音保持，防止吞字
                            true
                        } else if (gateHoldFrames > 0) {
                            gateHoldFrames--
                            true
                        } else {
                            false
                        }
                    }

                    currentLevel = if (shouldTransmit) rms else 0f

                    if (shouldTransmit) {
                        Protocol.writeHeader(packetBuf, Protocol.PKT_AUDIO, seq++)
                        try {
                            socket.send(
                                DatagramPacket(
                                    packetBuf,
                                    Protocol.HEADER_BYTES + read,
                                    address,
                                    Protocol.AUDIO_PORT
                                )
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            // 主动发送断开包，让电脑端托盘瞬间恢复待机灰色
            val bye = ByteArray(Protocol.HEADER_BYTES)
            Protocol.writeHeader(bye, Protocol.PKT_DISCONNECT, seq)
            try {
                socket.send(DatagramPacket(bye, bye.size, address, Protocol.AUDIO_PORT))
            } catch (_: Exception) {}
        } catch (_: Exception) {
        } finally {
            currentLevel = 0f
            lastPongElapsedMs = 0L
            try { aec?.release() } catch (_: Exception) {}
            try { ns?.release() } catch (_: Exception) {}
            try { recorder.stop() } catch (_: Exception) {}
            recorder.release()
            socket.close()
            activeSocket = null
        }
    }

    private fun computeRmsLevel(buf: ByteArray, offset: Int, len: Int): Float {
        var sum = 0.0
        var count = 0
        var i = offset
        while (i + 1 < offset + len) {
            val lo = buf[i].toInt() and 0xFF
            val hi = buf[i + 1].toInt()
            val sample = (hi shl 8) or lo
            sum += sample * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sum / count) / 14000.0
        return rms.toFloat().coerceIn(0f, 1f)
    }

    override fun onDestroy() {
        isRunning.set(false)
        isMuted.set(false)
        currentLevel = 0f
        lastPongElapsedMs = 0L
        try { activeSocket?.close() } catch (_: Exception) {}
        workerThread?.interrupt()
        pongThread?.interrupt()
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "lanmic_stream", "麦克风推流状态", NotificationManager.IMPORTANCE_LOW
        ).apply { setShowBadge(false) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
