package io.github.eversorhn.anonym.panic

import io.github.eversorhn.anonym.core.exec.PrivilegedExecutor

/**
 * Installs/removes the detached root daemon that watches for rapid power-button presses (via raw
 * `getevent` input-device monitoring, the only way to observe the power key outside the normal
 * Android app framework) and applies the password rotation directly from root context — so it
 * still works even if ANONYM's own process/foreground service has been killed.
 *
 * Backends: root is the strong, recommended path — the watcher orphans to a detached root daemon
 * and ANONYM re-arms it on boot. Shizuku is an experimental path (shell uid 2000): `getevent` works
 * there, and `locksettings set-password` usually works too but is not guaranteed across every
 * OEM/Android version, and there is no boot re-arm (Shizuku is not running that early). The
 * executor is injected, so this class is backend-agnostic; the caller decides which to use.
 *
 * Credentials at rest: the two secrets are written to a root-owned, mode-700 directory (mode-600
 * files) outside any world-writable path (deliberately NOT /data/local/tmp, which is world-writable
 * on stock Android) only for the brief moment between arming and the daemon starting. The daemon's
 * first act is to read them into its own memory and shred+unlink the files, so for the rest of the
 * armed lifetime the credentials live only in the daemon's RAM — nothing persists at rest to be
 * recovered by later root access, forensic imaging, or before-first-unlock device-encrypted storage.
 */
class PanicDaemonInstaller(private val executor: PrivilegedExecutor) {

    suspend fun findPowerKeyDevice(): String? {
        val result = executor.exec("getevent -pl")
        if (!result.isSuccess) return null
        var currentPath: String? = null
        val addDeviceRegex = Regex("""add device \d+: (/dev/input/\S+)""")
        for (line in result.stdout) {
            addDeviceRegex.find(line)?.let { currentPath = it.groupValues[1] }
            if (line.contains("KEY_POWER") && currentPath != null) {
                return currentPath
            }
        }
        return null
    }

    /**
     * Installs and starts the watcher daemon.
     *
     * Fail-safe: before any file is written, [oldCredential] is probed with `locksettings verify`.
     * If the device rejects it, [ArmResult.CredentialRejected] is returned and nothing is armed —
     * a daemon armed with a wrong current credential would report "Armed" but its trigger
     * (`locksettings set-password --old`) would silently fail, which is the one outcome this
     * feature must never have. Refusing to arm is strictly better than arming something that
     * cannot rotate.
     */
    suspend fun arm(
        oldCredential: String,
        newPassword: String,
        pressCount: Int,
        windowSeconds: Long,
    ): ArmResult {
        val device = findPowerKeyDevice() ?: return ArmResult.NoPowerKeyDeviceFound

        if (!verifyCredential(oldCredential)) return ArmResult.CredentialRejected

        val setupResult = executor.exec("mkdir -p $BASE_DIR && chmod 700 $BASE_DIR")
        if (!setupResult.isSuccess) return ArmResult.CommandFailed(setupResult.stderr.joinToString())

        val writeOld = executor.exec(
            "printf '%s' ${shellSingleQuote(oldCredential)} > $BASE_DIR/credential.old && chmod 600 $BASE_DIR/credential.old",
        )
        val writeNew = executor.exec(
            "printf '%s' ${shellSingleQuote(newPassword)} > $BASE_DIR/credential.new && chmod 600 $BASE_DIR/credential.new",
        )
        if (!writeOld.isSuccess || !writeNew.isSuccess) {
            return ArmResult.CommandFailed((writeOld.stderr + writeNew.stderr).joinToString())
        }

        val script = buildWatcherScript(device, pressCount, windowSeconds)
        val writeScript = executor.exec(
            "cat > $BASE_DIR/watch.sh << 'FA_PANIC_EOF'\n$script\nFA_PANIC_EOF\nchmod 700 $BASE_DIR/watch.sh",
        )
        if (!writeScript.isSuccess) return ArmResult.CommandFailed(writeScript.stderr.joinToString())

        // Stop any previous instance before starting a fresh one, then launch fully detached.
        executor.exec("pkill -f $BASE_DIR/watch.sh")
        val start = executor.exec("nohup sh $BASE_DIR/watch.sh > /dev/null 2>&1 &")
        return if (start.isSuccess) ArmResult.Armed else ArmResult.CommandFailed(start.stderr.joinToString())
    }

    /**
     * True only when the device confirms [credential] is the current lock-screen credential.
     * Android prints "Lock credential verified successfully" on success; anything else (non-zero
     * exit, "failed", or an unexpected/empty output) is treated as a rejection.
     */
    private suspend fun verifyCredential(credential: String): Boolean {
        val result = executor.exec("locksettings verify --old ${shellSingleQuote(credential)}")
        if (!result.isSuccess) return false
        return result.stdout.any { it.contains("verified successfully", ignoreCase = true) }
    }

    /** True when the detached watcher daemon is actually alive right now. */
    suspend fun isWatcherRunning(): Boolean {
        val result = executor.exec("pgrep -f $BASE_DIR/watch.sh")
        return result.isSuccess && result.stdout.any { it.isNotBlank() }
    }

    suspend fun disarm(): Boolean {
        executor.exec("pkill -f $BASE_DIR/watch.sh")
        // Shred any credential files the daemon may not have wiped (e.g. it died before
        // its startup self-wipe ran) before unlinking the directory.
        executor.exec(
            "for f in $BASE_DIR/credential.old $BASE_DIR/credential.new; do " +
                "[ -f \"\$f\" ] && dd if=/dev/urandom of=\"\$f\" bs=512 count=1 2>/dev/null; done",
        )
        val result = executor.exec("rm -rf $BASE_DIR")
        return result.isSuccess
    }

    private fun buildWatcherScript(device: String, pressCount: Int, windowSeconds: Long): String = """
        #!/system/bin/sh
        DEV='$device'
        PRESS_COUNT=$pressCount
        WINDOW_S=$windowSeconds
        BASE_DIR='$BASE_DIR'
        # Load both secrets into this process's memory, then shred+remove them from disk.
        # For the rest of the armed lifetime the credentials live only in RAM, so no
        # plaintext lock-screen password persists at rest (readable by later root access,
        # forensic imaging, or before-first-unlock in device-encrypted storage).
        OLD=${'$'}(cat "${'$'}BASE_DIR/credential.old" 2>/dev/null)
        NEW=${'$'}(cat "${'$'}BASE_DIR/credential.new" 2>/dev/null)
        for f in "${'$'}BASE_DIR/credential.old" "${'$'}BASE_DIR/credential.new"; do
          [ -f "${'$'}f" ] && dd if=/dev/urandom of="${'$'}f" bs=512 count=1 2>/dev/null
          rm -f "${'$'}f"
        done
        count=0
        last_ts=0
        getevent -l "${'$'}DEV" | while read -r line; do
          case "${'$'}line" in
            *EV_KEY*KEY_POWER*DOWN*)
              now=${'$'}(date +%s)
              elapsed=${'$'}((now - last_ts))
              if [ "${'$'}elapsed" -gt "${'$'}WINDOW_S" ]; then
                count=1
              else
                count=${'$'}((count + 1))
              fi
              last_ts=${'$'}now
              if [ "${'$'}count" -ge "${'$'}PRESS_COUNT" ]; then
                if [ -n "${'$'}NEW" ]; then
                  locksettings set-password --old "${'$'}OLD" "${'$'}NEW"
                fi
                count=0
              fi
              ;;
          esac
        done
    """.trimIndent()

    private fun shellSingleQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    sealed interface ArmResult {
        data object Armed : ArmResult
        data object NoPowerKeyDeviceFound : ArmResult

        /** The stored "current" credential was rejected by `locksettings verify`; nothing was armed. */
        data object CredentialRejected : ArmResult
        data class CommandFailed(val message: String) : ArmResult
    }

    companion object {
        private const val BASE_DIR = "/data/local/fa_panic"
    }
}
