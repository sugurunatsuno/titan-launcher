package jp.sugurunatsuno.titanlauncher.data

/**
 * Pure search/filter helpers for the app list. No Android dependencies so
 * this logic can be covered by plain JVM unit tests.
 */
object AppFilter {

    /**
     * Apps minus the hidden set. [hiddenKeys] may contain entry keys
     * ("<serial>|<package>/<class>", as persisted in settings) and/or bare
     * package names. Input order is preserved.
     */
    fun visibleApps(all: List<AppEntry>, hiddenKeys: Set<String>): List<AppEntry> =
        if (hiddenKeys.isEmpty()) {
            all
        } else {
            all.filter { it.key !in hiddenKeys && it.packageName !in hiddenKeys }
        }

    /** Alias expressing the package-name form of [visibleApps]. */
    fun excludeHiddenPackages(
        all: List<AppEntry>,
        hiddenPackages: Set<String>,
    ): List<AppEntry> = visibleApps(all, hiddenPackages)

    /**
     * Incremental (type-to-search) filter.
     *
     * - Blank query returns [visible] unchanged.
     * - Otherwise keeps apps whose label or package name contains the query,
     *   case-insensitively (spaces/hyphens in labels are ignored, so
     *   "googlemaps" matches "Google Maps").
     * - Ranking: label prefix matches first, then label contains, then
     *   package-only matches. The sort is stable, so input order is kept
     *   within each rank.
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

    /** [visibleApps] followed by [filter] in one call. */
    fun filter(
        all: List<AppEntry>,
        query: String,
        hiddenKeys: Set<String>,
    ): List<AppEntry> = filter(visibleApps(all, hiddenKeys), query)

    private fun compact(value: String): String =
        value.lowercase().filterNot { it.isWhitespace() || it == '-' || it == '_' }
}
