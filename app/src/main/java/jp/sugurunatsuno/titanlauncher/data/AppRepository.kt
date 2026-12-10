package jp.sugurunatsuno.titanlauncher.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Loads launchable apps via [LauncherApps] (SPEC Phase 1) and keeps the list
 * fresh through [LauncherApps.Callback] (SPEC Phase 4 tech stack).
 *
 * Includes every profile returned by [UserManager.getUserProfiles] (starting
 * with the primary user); by default the launcher's own package is excluded
 * so it never lists itself ([excludeOwnPackage] = false keeps it).
 */
class AppRepository(
    private val context: Context,
    private val excludeOwnPackage: Boolean = true,
) {

    /**
     * Scope owned by [startObserving] and cancelled by [stopObserving]. Null
     * while not observing, so a later [startObserving] recreates a live scope
     * instead of reusing a cancelled one.
     */
    private var scope: CoroutineScope? = null

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())

    /** Launchable apps, refreshed by [refreshApps] and the [LauncherApps.Callback]. */
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val appsCallback = createCallback {
        scope?.launch {
            // A package was added, changed or removed: drop icons decoded from
            // the old one so the list cannot keep showing a stale icon.
            AppIconCache.evictAll()
            refreshApps()
        }
    }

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
        val ownPackage = context.packageName

        val loadedByUser: List<Pair<UserHandle, List<LauncherActivityInfo>>> = buildList {
            val primaryActivities = try {
                apps.getActivityList(null, Process.myUserHandle())
            } catch (e: Exception) {
                emptyList()
            }
            add(Process.myUserHandle() to primaryActivities)
            for (user in userManager?.userProfiles.orEmpty()) {
                if (user == Process.myUserHandle()) continue
                val activities = try {
                    apps.getActivityList(null, user)
                } catch (e: Exception) {
                    emptyList()
                }
                add(user to activities)
            }
        }

        val seen = HashSet<String>()
        val result = ArrayList<AppEntry>()
        for ((user, activities) in loadedByUser) {
            val serial = userManager?.getSerialNumberForUser(user)?.toInt() ?: 0
            for (info in activities) {
                val component = info.componentName ?: continue
                if (excludeOwnPackage && component.packageName == ownPackage) continue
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

    /**
     * Reloads the list and publishes it to [apps]. Blocking; call from a
     * background dispatcher (the internal callback does so via [scope]).
     */
    fun refreshApps(): List<AppEntry> {
        val loaded = loadApps()
        _apps.value = loaded
        return loaded
    }

    /** Initial load plus [LauncherApps.Callback]-driven [apps] updates. */
    fun startObserving() {
        if (scope != null) return
        val observingScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope = observingScope
        observingScope.launch { refreshApps() }
        registerCallback(appsCallback)
    }

    /**
     * Stops the callback-driven updates started by [startObserving] and cancels
     * the scope behind them, so no task or child job outlives the observation.
     */
    fun stopObserving() {
        unregisterCallback(appsCallback)
        scope?.cancel()
        scope = null
    }

    /**
     * Launches [entry] with transition animations suppressed
     * (`makeCustomAnimation(context, 0, 0)`), falling back to a plain
     * ACTION_MAIN intent if [LauncherApps.startMainActivity] fails.
     *
     * The fallback intent always resolves against the calling user, so it is
     * skipped for other profiles: launching a work-profile entry must instead
     * report failure rather than start the personal profile's same-named app.
     */
    fun launchApp(entry: AppEntry): Boolean {
        val options = ActivityOptions.makeCustomAnimation(context, 0, 0)
        val myUser = Process.myUserHandle()
        val user = userManager?.getUserForSerialNumber(entry.userSerial.toLong())
            ?: myUser

        val apps = launcherApps
        if (apps != null) {
            try {
                apps.startMainActivity(
                    entry.componentName,
                    user,
                    null,
                    options.toBundle(),
                )
                return true
            } catch (e: Exception) {
                // Fall through to the plain intent path below.
            }
        }

        // ACTION_MAIN intents carry no user, so the fallback would target the
        // primary user's app of the same component (or fail outright).
        if (user != myUser) return false

        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                component = entry.componentName
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent, options.toBundle())
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Opens the system app-info screen for [entry]. */
    fun openAppDetails(entry: AppEntry): Boolean = openAppDetails(entry.packageName)

    /** Opens the system app-info screen for [packageName]. */
    fun openAppDetails(packageName: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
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
