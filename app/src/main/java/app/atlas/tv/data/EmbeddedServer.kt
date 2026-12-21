package app.atlas.tv.data

import android.content.Context
import go.mobile.Mobile

/** Lifecycle bridge to the Go server bundled in anthologycore.aar. */
object EmbeddedServer {
    @Volatile private var running = false

    @Synchronized
    fun start(context: Context, port: Int, bindLan: Boolean, username: String, password: String) {
        if (running) return
        val host = if (bindLan) "0.0.0.0" else "127.0.0.1"
        if (bindLan && !isValidLanCredentials(username, password)) {
            throw IllegalStateException("LAN access requires a valid username and password (at least 8 characters).")
        }
        val dataDir = context.filesDir.absolutePath
        val result = if (bindLan) {
            Mobile.startServerWithAuth(dataDir, host, port.toLong(), username, password)
        } else {
            Mobile.startServer(dataDir, host, port.toLong())
        }
        // Gomobile maps Go error returns to Java exceptions; reaching here means started.
        running = true
    }

    @Synchronized
    fun stop() {
        if (!running) return
        Mobile.stopServer()
        running = false
    }

    fun isRunning(): Boolean = running
}
