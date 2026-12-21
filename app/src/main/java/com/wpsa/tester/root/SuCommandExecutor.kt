package com.wpsa.tester.root

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.wpsa.tester.core.logging.AppLogger
import com.wpsa.tester.core.logging.LogLevel
import com.wpsa.tester.core.result.ShellResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SuCommandExecutor @Inject constructor(
    private val logger: AppLogger
) {
    // Detect forbidden injection characters in individual arguments
    private val safeArgument = Regex("[a-zA-Z0-9_./:-]+")

    suspend fun execute(command: String, timeoutSec: Long = 15): ShellResult = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        // Never put command text, arguments or output in logs or errors.
        val result = try {
            withTimeoutOrNull(timeoutSec * 1000) {
                suspendCancellableCoroutine<Shell.Result> { continuation ->
                    Shell.cmd(command).submit { response -> continuation.resume(response) }
                }
            }
        } catch (e: RuntimeException) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
        val elapsed = (System.nanoTime() - start) / 1_000_000
        val success = result?.isSuccess == true
        val code = result?.code ?: -1
        logger.log(
            "SuCommandExecutor", "result", "Exit $code", elapsed,
            if (success) LogLevel.DEBUG else LogLevel.WARN
        )
        ShellResult(
            "[private]", success, code, result?.out.orEmpty(),
            result?.err ?: listOf("Command unavailable or timed out"), elapsed
        )
    }

    /**
     * Executes safe shell command with sanitized arguments to prevent shell injection.
     */
    suspend fun executeEscaped(vararg args: String): ShellResult {
        for (arg in args) {
            if (!safeArgument.matches(arg)) {
                logger.log(
                    component = "SuCommandExecutor",
                    operation = "security_reject",
                    result = "Rejected unsafe argument",
                    level = LogLevel.ERROR
                )
                return ShellResult(
                    command = "[private]",
                    isSuccess = false,
                    exitCode = -1,
                    stdout = emptyList(),
                    stderr = listOf("Security violation: argument contains forbidden shell metacharacters"),
                    durationMs = 0
                )
            }
        }
        val command = args.joinToString(" ")
        return execute(command)
    }
}
