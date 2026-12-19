package com.ducmanh.ultra11x.shizuku

import androidx.annotation.Keep
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

@Keep
class RearShellUserService : IRearShellService.Stub {

    constructor() : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(cmd: String): String {
        var process: Process? = null
        return try {
            val started = ProcessBuilder("sh", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            process = started

            val buffer = StringBuilder()
            val readerThread = Thread {
                try {
                    started.inputStream.bufferedReader().use { reader ->
                        val chunk = CharArray(2048)
                        while (true) {
                            val n = reader.read(chunk)
                            if (n <= 0) break
                            synchronized(buffer) {
                                buffer.append(chunk, 0, n)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }.apply {
                isDaemon = true
                start()
            }

            val finished = started.waitFor(15, TimeUnit.SECONDS)
            if (!finished) {
                started.destroy()
                readerThread.join(300L)
                return "-1\nHết thời gian chờ (15s)"
            }
            readerThread.join(500L)
            val output = synchronized(buffer) { buffer.toString().trim() }
            val exitCode = started.exitValue()
            "$exitCode\n$output"
        } catch (e: Exception) {
            "-1\n${e.message ?: e.javaClass.simpleName}"
        } finally {
            try {
                process?.destroy()
            } catch (_: Exception) {
            }
        }
    }
}
