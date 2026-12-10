package jp.sugurunatsuno.titanlauncher.data

/**
 * Search/filter helpers kept for existing callers; the canonical pure
 * logic lives in [AppFilter].
 */
object AppSearch {

    /** Apps minus the hidden set. Input order (alphabetical) is preserved. */
    fun visibleApps(all: List<AppEntry>, hiddenKeys: Set<String>): List<AppEntry> =
        AppFilter.visibleApps(all, hiddenKeys)

    /** Incremental filter; see [AppFilter.filter]. */
    fun filter(visible: List<AppEntry>, query: String): List<AppEntry> =
        AppFilter.filter(visible, query)

    /** Pinned apps in their stored order; entries that no longer exist are dropped. */
    fun resolvePinned(all: List<AppEntry>, pinnedKeys: List<String>): List<AppEntry> {
        if (pinnedKeys.isEmpty()) return emptyList()
        val byKey = all.associateBy { it.key }
        return pinnedKeys.mapNotNull { byKey[it] }
    }
}
