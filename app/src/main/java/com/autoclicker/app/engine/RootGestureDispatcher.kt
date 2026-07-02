package com.autoclicker.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataOutputStream

/**
 * Delivers gestures by shelling out to `su -c "input tap/swipe ..."`. Faster and works
 * inside apps that block accessibility gestures, but requires a rooted device.
 *
 * Root availability is probed once (lazily) and cached.
 */
class RootGestureDispatcher : GestureDispatcher {

    @Volatile
    private var rootAvailable: Boolean? = null

    override fun isReady(): Boolean = rootAvailable ?: probeRoot().also { rootAvailable = it }

    override suspend fun tap(x: Int, y: Int) {
        runAsRoot("input tap $x $y")
    }

    override suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Long) {
        runAsRoot("input swipe $startX $startY $endX $endY $durationMs")
    }

    private fun probeRoot(): Boolean = try {
        val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
        val exit = process.waitFor()
        val output = process.inputStream.bufferedReader().readText()
        exit == 0 && output.contains("uid=0")
    } catch (t: Throwable) {
        false
    }

    private suspend fun runAsRoot(command: String) = withContext(Dispatchers.IO) {
        try {
            // Keep a single su session open and pipe the command in; this avoids the
            // per-call latency of spawning `su -c` for every tap.
            val process = ProcessBuilder("su").redirectErrorStream(true).start()
            DataOutputStream(process.outputStream).use { out ->
                out.writeBytes("$command\n")
                out.writeBytes("exit\n")
                out.flush()
            }
            val exit = process.waitFor()
            if (exit != 0) {
                throw GestureDispatchException("Root command failed (exit $exit): $command")
            }
        } catch (e: GestureDispatchException) {
            throw e
        } catch (t: Throwable) {
            rootAvailable = false
            throw GestureDispatchException("Failed to run root command: $command", t)
        }
    }
}
