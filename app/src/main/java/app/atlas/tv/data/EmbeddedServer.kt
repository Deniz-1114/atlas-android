package app.atlas.tv.data

import android.content.Context
import dalvik.system.DexFile
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier

/** Lifecycle bridge to the Go server bundled in anthologycore.aar. */
object EmbeddedServer {
    @Volatile private var running = false
    @Volatile private var bindingClass: Class<*>? = null

    @Synchronized
    fun start(context: Context, port: Int, bindLan: Boolean, username: String, password: String) {
        if (running) return
        val host = if (bindLan) "0.0.0.0" else "127.0.0.1"
        if (bindLan && !isValidLanCredentials(username, password)) {
            throw IllegalStateException("LAN access requires a valid username and password (at least 8 characters).")
        }
        val cls = findBindingClass(context)
        val method = if (bindLan) "startServerWithAuth" else "startServer"
        val args = if (bindLan) {
            arrayOf(context.filesDir.absolutePath, host, port.toLong(), username, password)
        } else {
            arrayOf(context.filesDir.absolutePath, host, port.toLong())
        }
        invoke(cls, method, *args)
        running = true
    }

    @Synchronized
    fun stop() {
        if (!running) return
        invoke(bindingClass ?: throw IllegalStateException("Embedded server binding is unavailable"), "stopServer")
        running = false
    }

    fun isRunning(): Boolean = running

    private fun findBindingClass(context: Context): Class<*> {
        bindingClass?.let { return it }
        // gomobile's generated Java package is derived from the Go import path and can
        // vary between server releases. Find the generated wrapper by its API instead
        // of compiling against one guessed package name.
        val dex = DexFile(context.applicationInfo.sourceDir)
        val name = dex.entries().asSequence().firstOrNull { candidate ->
            candidate.endsWith(".Mobile") && runCatching {
                val cls = context.classLoader.loadClass(candidate)
                cls.methods.any { it.name.equals("startServer", ignoreCase = true) }
            }.getOrDefault(false)
        } ?: throw IllegalStateException("The embedded server AAR is missing or has no gomobile Mobile binding")
        return context.classLoader.loadClass(name).also { bindingClass = it }
    }

    private fun invoke(cls: Class<*>, name: String, vararg args: Any?) {
        val method = cls.methods.firstOrNull {
            it.name.equals(name, ignoreCase = true) && it.parameterTypes.size == args.size && Modifier.isStatic(it.modifiers)
        } ?: throw IllegalStateException("Embedded server binding does not provide $name")
        try {
            method.invoke(null, *args)
        } catch (e: InvocationTargetException) {
            throw (e.targetException ?: e)
        }
    }
}
