package app.atlas.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import app.atlas.tv.MainActivity
import app.atlas.tv.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import mobile.Mobile

class AtlasServerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopEmbeddedServer()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val host = intent?.getStringExtra(EXTRA_HOST) ?: "127.0.0.1"
        val port = intent?.getIntExtra(EXTRA_PORT, 8085) ?: 8085
        val username = intent?.getStringExtra(EXTRA_LAN_USERNAME).orEmpty()
        val password = intent?.getStringExtra(EXTRA_LAN_PASSWORD).orEmpty()

        val notif = buildNotification("Atlas sunucusu başlatılıyor ($host:$port)...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        scope.launch {
            try {
                if (Mobile.isRunning()) {
                    Mobile.stopServer()
                }
                Mobile.startServerWithAuth(filesDir.absolutePath, host, port.toLong(), username, password)
                val lan = Mobile.getLANURL()
                val base = Mobile.getBaseURL()
                _state.value = ServerStatus(
                    running = true,
                    baseUrl = base,
                    lanUrl = lan,
                    host = host,
                    port = port,
                    error = null
                )
                val statusText = if (host == "0.0.0.0" && lan.isNotBlank()) {
                    "Aktif • LAN: $lan"
                } else {
                    "Aktif • $base"
                }
                val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID, buildNotification(statusText))
            } catch (e: Exception) {
                _state.value = ServerStatus(
                    running = false,
                    host = host,
                    port = port,
                    error = e.message ?: "Sunucu başlatılamadı"
                )
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        stopEmbeddedServer()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopEmbeddedServer() {
        runCatching {
            if (Mobile.isRunning()) {
                Mobile.stopServer()
            }
        }
        _state.value = ServerStatus(running = false)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Atlas Sunucu Servisi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Cihaz içi Atlas yayın motoru durumu"
            }
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AtlasServerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Atlas Yayın Motoru")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Durdur", stopIntent)
            .build()
    }

    data class ServerStatus(
        val running: Boolean = false,
        val baseUrl: String = "",
        val lanUrl: String = "",
        val host: String = "127.0.0.1",
        val port: Int = 8085,
        val error: String? = null
    )

    companion object {
        private const val CHANNEL_ID = "atlas_server_channel"
        private const val NOTIF_ID = 8085
        const val ACTION_START = "app.atlas.tv.action.START_SERVER"
        const val ACTION_STOP = "app.atlas.tv.action.STOP_SERVER"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_LAN_USERNAME = "lan_username"
        const val EXTRA_LAN_PASSWORD = "lan_password"

        private val _state = MutableStateFlow(ServerStatus())
        val state: StateFlow<ServerStatus> = _state

        fun start(context: Context, bindLan: Boolean, port: Int, username: String = "", password: String = "") {
            val host = if (bindLan) "0.0.0.0" else "127.0.0.1"
            val intent = Intent(context, AtlasServerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_HOST, host)
                putExtra(EXTRA_PORT, port)
                putExtra(EXTRA_LAN_USERNAME, username)
                putExtra(EXTRA_LAN_PASSWORD, password)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AtlasServerService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
