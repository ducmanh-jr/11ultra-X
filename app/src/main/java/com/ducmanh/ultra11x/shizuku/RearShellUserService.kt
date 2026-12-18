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
            process = ProcessBuilder("sh", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val finished = process.waitFor(15, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                return "-1\nHết thời gian chờ (15s)"
            }
            val exitCode = process.exitValue()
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
