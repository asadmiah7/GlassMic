package io.mo.glassmic.root

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

object ShizukuHelper {
    fun isReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun requestPermissionIfNeeded() {
        try {
            if (Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
            ) {
                Shizuku.requestPermission(1001)
            }
        } catch (_: Throwable) {
        }
    }

    fun startProcess(command: String): Process {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        val raw = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process

        return object : Process() {
            override fun getOutputStream(): OutputStream = raw.outputStream
            override fun getInputStream(): InputStream = raw.inputStream
            override fun getErrorStream(): InputStream = raw.errorStream

            override fun exitValue(): Int {
                return try {
                    raw.exitValue()
                } catch (e: IllegalArgumentException) {
                    throw IllegalThreadStateException(e.message)
                }
            }

            override fun waitFor(): Int {
                while (true) {
                    try {
                        return raw.exitValue()
                    } catch (_: IllegalArgumentException) {
                        Thread.sleep(20)
                    }
                }
            }

            override fun waitFor(timeout: Long, unit: TimeUnit): Boolean {
                val timeoutNanos = unit.toNanos(timeout)
                val start = System.nanoTime()
                while (true) {
                    try {
                        raw.exitValue()
                        return true
                    } catch (_: IllegalArgumentException) {
                        if (System.nanoTime() - start >= timeoutNanos) return false
                        Thread.sleep(20)
                    }
                }
            }

            override fun destroy() {
                raw.destroy()
            }

            override fun destroyForcibly(): Process {
                raw.destroyForcibly()
                return this
            }

            override fun isAlive(): Boolean {
                return try {
                    raw.exitValue()
                    false
                } catch (_: IllegalArgumentException) {
                    true
                }
            }
        }
    }
}
