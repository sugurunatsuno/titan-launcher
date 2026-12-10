package jp.sugurunatsuno.titanlauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import java.text.Collator
import java.util.Locale

/**
 * Loads launchable apps via [LauncherApps] (SPEC Phase 1) and keeps the list
 * fresh through [LauncherApps.Callback] (SPEC Phase 4 tech stack).
 *
 * Includes every profile returned by [UserManager.getUserProfiles]; the
 * launcher's own package is excluded so it never lists itself.
 */
class AppRepository(private val context: Context) {

    private val launcherApps: LauncherApps?
        get() = context.getSystemService(LauncherApps::class.java)

    private val userManager: UserManager?
        get() = context.getSystemService(UserManager::class.java)

    /**
     * Blocking load; call from a background dispatcher. Returns entries
     * sorted by label with the default locale collator (hiragana/kanji order
     * for Japanese labels).
     */
    fun loadApps(): List<AppEntry> {
        val apps = launcherApps ?: return emptyList()
        val profiles = userManager?.userProfiles?.takeIf { it.isNotEmpty() }
            ?: listOf(Process.myUserHandle())
        val ownPackage = context.packageName

        val seen = HashSet<String>()
        val result = ArrayList<AppEntry>()
        for (user in profiles) {
            val activities = try {
                apps.getActivityList(null, user)
            } catch (e: Exception) {
                emptyList()
            }
            val serial = userManager?.getSerialNumberForUser(user)?.toInt() ?: 0
            for (info in activities) {
                val component = info.componentName ?: continue
                if (component.packageName == ownPackage) continue
                val entry = AppEntry(
                    label = info.label?.toString()?.takeIf { it.isNotBlank() }
                        ?: component.packageName,
                    packageName = component.packageName,
                    className = component.className,
                    userSerial = serial,
                )
                if (seen.add(entry.key)) result += entry
            }
        }

        val collator = Collator.getInstance(Locale.getDefault())
        return result.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    /** Callback that invokes [onChanged] (on the main thread) whenever apps change. */
    fun createCallback(onChanged: () -> Unit): LauncherApps.Callback =
        object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) = onChanged()
            override fun onPackageChanged(packageName: String, user: UserHandle) = onChanged()
            override fun onPackageRemoved(packageName: String, user: UserHandle) = onChanged()
            override fun onPackagesAvailable(
                packageNames: Array<String>,
                user: UserHandle,
                replacing: Boolean,
            ) = onChanged()

            override fun onPackagesUnavailable(
                packageNames: Array<String>,
                user: UserHandle,
                replacing: Boolean,
            ) = onChanged()

            override fun onShortcutsChanged(
                packageName: String,
                shortcuts: List<ShortcutInfo>,
                user: UserHandle,
            ) = onChanged()
            override fun onPackagesSuspended(packageNames: Array<String>, user: UserHandle) =
                onChanged()

            override fun onPackagesUnsuspended(packageNames: Array<String>, user: UserHandle) =
                onChanged()
        }

    fun registerCallback(callback: LauncherApps.Callback) {
        try {
            launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            // Registration is best-effort; onResume reloads cover this path.
        }
    }

    fun unregisterCallback(callback: LauncherApps.Callback) {
        try {
            launcherApps?.unregisterCallback(callback)
        } catch (e: Exception) {
            // Already unregistered or service gone; nothing to clean up.
        }
    }
}
