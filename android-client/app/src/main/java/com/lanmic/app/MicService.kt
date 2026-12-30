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
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

class MicService : Service() {
    companion object {
        const val EXTRA_IP = "target_ip"
        const val EXTRA_HOST = "target_host"
        val isRunning = AtomicBoolean(false)
        @Volatile var currentLevel: Float = 0f
        @Volatile var activeIp: String = ""
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var workerThread: Thread? = null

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

        createNotificationChannel()
        val openAppIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = Notification.Builder(this, "lanmic_stream")
            .setContentTitle("LanMic 正在收音")
            .setContentText("推流至 $host ($ip)")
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

        workerThread = Thread { streamLoop(ip) }.apply {
            priority = Thread.MAX_PRIORITY
            start()
        }

        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun streamLoop(ip: String) {
        val minBuf = AudioRecord.getMinBufferSize(
            Protocol.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            Protocol.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf, 4096)
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            stopSelf()
            return
        }

        val socket = DatagramSocket()
        val address = InetAddress.getByName(ip)
        val packetBuf = ByteArray(Protocol.HEADER_BYTES + Protocol.PCM_FRAME_BYTES)
        var seq = 1

        try {
            recorder.startRecording()
            while (isRunning.get()) {
                val read = recorder.read(packetBuf, Protocol.HEADER_BYTES, Protocol.PCM_FRAME_BYTES)
                if (read > 0) {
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
                    currentLevel = computeRmsLevel(packetBuf, Protocol.HEADER_BYTES, read)
                }
            }
            val bye = ByteArray(Protocol.HEADER_BYTES)
            Protocol.writeHeader(bye, Protocol.PKT_DISCONNECT, seq)
            try {
                socket.send(DatagramPacket(bye, bye.size, address, Protocol.AUDIO_PORT))
            } catch (_: Exception) {}
        } catch (_: Exception) {
        } finally {
            currentLevel = 0f
            try { recorder.stop() } catch (_: Exception) {}
            recorder.release()
            socket.close()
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
        currentLevel = 0f
        workerThread?.interrupt()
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
