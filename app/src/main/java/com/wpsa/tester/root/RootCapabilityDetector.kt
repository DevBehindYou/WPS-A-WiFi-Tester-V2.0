package com.wpsa.tester.root

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RootCapabilityDetector @Inject constructor(
    private val executor: SuCommandExecutor
) {
    suspend fun isRootAvailable(): Boolean = withContext(Dispatchers.IO) {
        try {
            Shell.isAppGrantedRoot() != false && Shell.getShell().isRoot
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            false
        }
    }

    suspend fun getUid(): String {
        return executor.execute("id -u").outString.trim()
    }

    suspend fun getSELinuxStatus(): String {
        return executor.execute("getenforce").outString.trim()
    }

    suspend fun checkCommonCommands(): Map<String, Boolean> {
        val commands = listOf("wpa_cli", "wpa_supplicant", "iw", "ip", "getprop", "svc")
        val results = mutableMapOf<String, Boolean>()
        for (cmd in commands) {
            val res = executor.execute("which $cmd")
            results[cmd] = res.isSuccess && res.outString.isNotBlank()
        }
        return results
    }
}
