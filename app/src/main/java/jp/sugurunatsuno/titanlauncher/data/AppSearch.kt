package jp.sugurunatsuno.titanlauncher.data

/**
 * Pure search/filter helpers for the app list. No Android dependencies so
 * this logic can be covered by plain JVM unit tests.
 */
object AppSearch {

    /** Apps minus the hidden set. Input order (alphabetical) is preserved. */
    fun visibleApps(all: List<AppEntry>, hiddenKeys: Set<String>): List<AppEntry> =
        if (hiddenKeys.isEmpty()) all else all.filter { it.key !in hiddenKeys }

    /**
     * Incremental (type-to-search) filter.
     *
     * - Blank query returns [visible] unchanged (alphabetical order).
     * - Otherwise keeps apps whose label or package name contains the query
     *   (case-insensitive; spaces/hyphens in labels are ignored, so
     *   "googlemaps" matches "Google Maps").
     * - Ranking: label prefix matches first, then label contains, then
     *   package-only matches. The sort is stable, so alphabetical order is
     *   kept within each rank.
     */
    fun filter(visible: List<AppEntry>, query: String): List<AppEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return visible
        val qCompact = compact(q)

        fun rankOf(entry: AppEntry): Int {
            val label = entry.label.lowercase()
            return when {
                label.startsWith(q) || compact(label).startsWith(qCompact) -> 0
                label.contains(q) || compact(label).contains(qCompact) -> 1
                else -> 2 // package-name-only match
            }
        }

        return visible
            .filter { entry ->
                entry.label.lowercase().contains(q) ||
                    compact(entry.label).contains(qCompact) ||
                    entry.packageName.lowercase().contains(q)
            }
            .sortedBy { rankOf(it) }
    }

    /** Pinned apps in their stored order; entries that no longer exist are dropped. */
    fun resolvePinned(all: List<AppEntry>, pinnedKeys: List<String>): List<AppEntry> {
        if (pinnedKeys.isEmpty()) return emptyList()
        val byKey = all.associateBy { it.key }
        return pinnedKeys.mapNotNull { byKey[it] }
    }

    private fun compact(value: String): String =
        value.lowercase().filterNot { it.isWhitespace() || it == '-' || it == '_' }
}
