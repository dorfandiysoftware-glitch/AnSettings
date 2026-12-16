package com.dorfik.ansettings

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuState { MISSING, NO_PERMISSION, READY }

/** Runs shell commands with Shizuku (adb-level rights). Everything here may throw if Shizuku is not running. */
object Shell {
    const val REQUEST_CODE = 4242

    fun state(): ShizukuState = try {
        when {
            !Shizuku.pingBinder() -> ShizukuState.MISSING
            Shizuku.isPreV11() -> ShizukuState.MISSING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
            else -> ShizukuState.NO_PERMISSION
        }
    } catch (t: Throwable) {
        ShizukuState.MISSING
    }

    fun requestPermission() {
        try { Shizuku.requestPermission(REQUEST_CODE) } catch (_: Throwable) {}
    }

    /** Output of `sh -c cmd`. Not for the main thread. `newProcess` is private in the Shizuku API, hence reflection. */
    fun run(cmd: String): String {
        val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor()
        return (out + err).trim()
    }
}
