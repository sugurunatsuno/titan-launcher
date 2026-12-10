package jp.sugurunatsuno.titanlauncher.data

import android.content.ComponentName

/**
 * One launchable activity shown by the launcher.
 *
 * Kept as plain strings (+ user serial number) so filtering/ordering logic
 * stays unit-testable without Android framework objects, and so the
 * persistent [key] can be stored directly in DataStore.
 */
data class AppEntry(
    val label: String,
    val packageName: String,
    val className: String,
    val userSerial: Int,
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, className)

    /** Stable identity across reboots: "&lt;userSerial&gt;|&lt;package&gt;/&lt;class&gt;". */
    val key: String
        get() = "$userSerial|$packageName/$className"
}
