package jp.sugurunatsuno.titanlauncher.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager

/**
 * Launches apps with the transition animations suppressed
 * (`makeCustomAnimation(ctx, 0, 0)`, SPEC Phase 1).
 */
object AppLauncher {

    /** Returns true when a launch intent was handed to the system. */
    fun launch(context: Context, entry: AppEntry): Boolean {
        val options = ActivityOptions.makeCustomAnimation(context, 0, 0)

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)
        val user = userManager?.getUserForSerialNumber(entry.userSerial.toLong())
            ?: Process.myUserHandle()

        try {
            launcherApps?.startMainActivity(
                entry.componentName,
                user,
                null,
                options.toBundle(),
            )
            return true
        } catch (e: Exception) {
            // Fall through to the plain intent path below.
        }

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
}
