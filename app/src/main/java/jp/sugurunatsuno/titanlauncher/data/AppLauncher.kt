package jp.sugurunatsuno.titanlauncher.data

import android.content.Context

/**
 * Launches apps with the transition animations suppressed
 * (`makeCustomAnimation(ctx, 0, 0)`, SPEC Phase 1). The implementation
 * lives in [AppRepository.launchApp]; this object keeps the old call sites.
 */
object AppLauncher {

    /** Returns true when a launch intent was handed to the system. */
    fun launch(context: Context, entry: AppEntry): Boolean =
        AppRepository(context).launchApp(entry)
}
