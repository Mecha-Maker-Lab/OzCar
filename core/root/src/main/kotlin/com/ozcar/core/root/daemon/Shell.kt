package com.ozcar.core.root.daemon

import java.util.concurrent.TimeUnit

/** تشغيل أوامر النظام من داخل عملية الجذر، مع مهلة حتى لا يعلق أي أمر للأبد. */
internal object Shell {
    data class Result(val code: Int, val out: String)

    fun run(vararg command: String, timeoutSec: Long = 10): Result = try {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val finished = process.waitFor(timeoutSec, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            Result(-1, "")
        } else {
            Result(process.exitValue(), process.inputStream.bufferedReader().readText())
        }
    } catch (e: java.io.IOException) {
        Result(-1, e.message.orEmpty())
    }
}
