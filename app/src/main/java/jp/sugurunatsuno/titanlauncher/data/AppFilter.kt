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
     * - Matches case-insensitively and normalises full-width ASCII and
     *   katakana/hiragana (so "かめら" matches "カメラ").
     * - Also supports Romaji-to-kana matching including in-progress trailing
     *   consonants (e.g. "kam" -> "カメラ", "epik" -> "エピックセブン",
     *   "karen" -> "カレンダー").
     * - Ranking: label prefix matches first (0), then label contains (1), then
     *   package-only matches (2). The sort is stable, so input order is kept
     *   within each rank.
     */
    fun filter(visible: List<AppEntry>, query: String): List<AppEntry> {
        val raw = query.trim()
        if (raw.isEmpty()) return visible

        val qNorm = normalize(raw)
        val qCompact = compact(qNorm)
        val romaji = parseRomajiQuery(qNorm)

        fun rankOf(entry: AppEntry): Int? {
            val labelNorm = normalize(entry.label)
            val labelCompact = compact(labelNorm)
            val pkg = entry.packageName.lowercase()

            val isLabelPrefix =
                labelNorm.startsWith(qNorm) ||
                    (qCompact.isNotEmpty() && labelCompact.startsWith(qCompact)) ||
                    (romaji != null && romaji.matchesPrefix(labelCompact))
            if (isLabelPrefix) return 0

            val isLabelContains =
                labelNorm.contains(qNorm) ||
                    (qCompact.isNotEmpty() && labelCompact.contains(qCompact)) ||
                    (romaji != null && romaji.matchesContains(labelCompact))
            if (isLabelContains) return 1

            if (pkg.contains(qNorm)) return 2
            return null
        }

        return visible
            .mapNotNull { entry -> rankOf(entry)?.let { rank -> entry to rank } }
            .sortedBy { it.second }
            .map { it.first }
    }

    /** [visibleApps] followed by [filter] in one call. */
    fun filter(
        all: List<AppEntry>,
        query: String,
        hiddenKeys: Set<String>,
    ): List<AppEntry> = filter(visibleApps(all, hiddenKeys), query)

    /**
     * Normalises katakana to hiragana and full-width ASCII alphanumerics to
     * half-width lowercase ASCII so kana and English queries match uniformly.
     */
    internal fun normalize(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            val mapped = when (ch) {
                in 'ァ'..'ヶ' -> (ch.code - 0x60).toChar()
                in 'Ａ'..'Ｚ' -> (ch.code - 'Ａ'.code + 'a'.code).toChar()
                in 'ａ'..'ｚ' -> (ch.code - 'ａ'.code + 'a'.code).toChar()
                in '０'..'９' -> (ch.code - '０'.code + '0'.code).toChar()
                '　' -> ' '
                else -> ch.lowercaseChar()
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    private fun compact(normalized: String): String =
        normalized.filterNot { it.isWhitespace() || it == '-' || it == '_' || it == '・' }

    private data class RomajiQuery(
        val prefix: String,
        val trailingChars: Set<Char>,
    ) {
        fun matchesPrefix(target: String): Boolean {
            if (!target.startsWith(prefix)) return false
            if (trailingChars.isEmpty()) return true
            val next = target.getOrNull(prefix.length) ?: return false
            return next in trailingChars
        }

        fun matchesContains(target: String): Boolean {
            if (prefix.isEmpty()) {
                return target.any { it in trailingChars }
            }
            if (trailingChars.isEmpty()) {
                return target.contains(prefix)
            }
            var from = 0
            while (true) {
                val idx = target.indexOf(prefix, from)
                if (idx < 0) return false
                val next = target.getOrNull(idx + prefix.length)
                if (next != null && next in trailingChars) return true
                from = idx + 1
            }
        }
    }

    private fun parseRomajiQuery(normalized: String): RomajiQuery? {
        val clean = normalized.filterNot { it.isWhitespace() }
        if (clean.isEmpty()) return null
        if (clean.any { it !in 'a'..'z' && it != '-' }) return null

        val out = StringBuilder()
        var i = 0
        var sokuonCount = 0
        while (i < clean.length) {
            // Try longest table match (3, 2, then 1 char).
            val matched = matchRomajiTable(clean, i)
            if (matched != null) {
                out.append(matched.second)
                i += matched.first
                sokuonCount = 0
                continue
            }

            val ch = clean[i]
            // Sokuon (geminate consonant like "kk", "pp", "tt", "ss", "cc")
            if (i + 1 < clean.length &&
                ch == clean[i + 1] &&
                ch in SOKUON_CONSONANTS &&
                sokuonCount == 0
            ) {
                out.append('っ')
                i += 1
                sokuonCount += 1
                continue
            }

            // Syllabic 'n' before a consonant other than 'y' / 'n' / vowels
            if (ch == 'n' && i + 1 < clean.length) {
                val next = clean[i + 1]
                if (next == 'n') {
                    out.append('ん')
                    i += 2
                    sokuonCount = 0
                    continue
                }
                if (next !in VOWELS && next != 'y') {
                    out.append('ん')
                    i += 1
                    sokuonCount = 0
                    continue
                }
            }

            // Remaining suffix may be an in-progress consonant prefix at the end.
            val rest = clean.substring(i)
            val trailing = TRAILING_PREFIX_CHARS[rest] ?: return null
            return RomajiQuery(out.toString(), trailing)
        }

        val kana = out.toString()
        if (kana.isEmpty()) return null
        return RomajiQuery(kana, emptySet())
    }

    private fun matchRomajiTable(s: String, index: Int): Pair<Int, String>? {
        if (index + 3 <= s.length) {
            ROMAJI_3[s.substring(index, index + 3)]?.let { return 3 to it }
        }
        if (index + 2 <= s.length) {
            ROMAJI_2[s.substring(index, index + 2)]?.let { return 2 to it }
        }
        ROMAJI_1[s[index]]?.let { return 1 to it }
        return null
    }

    private val VOWELS = setOf('a', 'i', 'u', 'e', 'o')
    private val SOKUON_CONSONANTS = setOf(
        'k', 's', 't', 'c', 'h', 'f', 'm', 'r', 'w', 'g', 'z', 'j', 'd', 'b', 'p', 'v',
    )

    private val ROMAJI_1 = mapOf(
        'a' to "あ", 'i' to "い", 'u' to "う", 'e' to "え", 'o' to "お",
        '-' to "ー",
    )

    private val ROMAJI_2 = mapOf(
        "ka" to "か", "ki" to "き", "ku" to "く", "ke" to "け", "ko" to "こ",
        "sa" to "さ", "si" to "し", "su" to "す", "se" to "せ", "so" to "そ",
        "ta" to "た", "ti" to "ち", "tu" to "つ", "te" to "て", "to" to "と",
        "na" to "な", "ni" to "に", "nu" to "ぬ", "ne" to "ね", "no" to "の",
        "ha" to "は", "hi" to "ひ", "hu" to "ふ", "he" to "へ", "ho" to "ほ",
        "fu" to "ふ", "fa" to "ふぁ", "fi" to "ふぃ", "fe" to "ふぇ", "fo" to "ふぉ",
        "ma" to "ま", "mi" to "み", "mu" to "む", "me" to "め", "mo" to "も",
        "ya" to "や", "yu" to "ゆ", "yo" to "よ",
        "ra" to "ら", "ri" to "り", "ru" to "る", "re" to "れ", "ro" to "ろ",
        "wa" to "わ", "wi" to "うぃ", "we" to "うぇ", "wo" to "を",
        "ga" to "が", "gi" to "ぎ", "gu" to "ぐ", "ge" to "げ", "go" to "ご",
        "za" to "ざ", "zi" to "じ", "zu" to "ず", "ze" to "ぜ", "zo" to "ぞ",
        "ja" to "じゃ", "ji" to "じ", "ju" to "じゅ", "je" to "じぇ", "jo" to "じょ",
        "da" to "だ", "di" to "ぢ", "du" to "づ", "de" to "で", "do" to "ど",
        "ba" to "ば", "bi" to "び", "bu" to "ぶ", "be" to "べ", "bo" to "ぼ",
        "pa" to "ぱ", "pi" to "ぴ", "pu" to "ぷ", "pe" to "ぺ", "po" to "ぽ",
        "va" to "ゔぁ", "vi" to "ゔぃ", "vu" to "ゔ", "ve" to "ゔぇ", "vo" to "ゔぉ",
        "la" to "ぁ", "li" to "ぃ", "lu" to "ぅ", "le" to "ぇ", "lo" to "ぉ",
        "xa" to "ぁ", "xi" to "ぃ", "xu" to "ぅ", "xe" to "ぇ", "xo" to "ぉ",
        "ca" to "か", "cu" to "く", "co" to "こ",
    )

    private val ROMAJI_3 = mapOf(
        "shi" to "し", "sha" to "しゃ", "shu" to "しゅ", "she" to "しぇ", "sho" to "しょ",
        "sya" to "しゃ", "syi" to "しぃ", "syu" to "しゅ", "sye" to "しぇ", "syo" to "しょ",
        "chi" to "ち", "cha" to "ちゃ", "chu" to "ちゅ", "che" to "ちぇ", "cho" to "ちょ",
        "tya" to "ちゃ", "tyi" to "ちぃ", "tyu" to "ちゅ", "tye" to "ちぇ", "tyo" to "ちょ",
        "cya" to "ちゃ", "cyu" to "ちゅ", "cyo" to "ちょ",
        "tsu" to "つ", "tsa" to "つぁ", "tsi" to "つぃ", "tse" to "つぇ", "tso" to "つぉ",
        "kya" to "きゃ", "kyu" to "きゅ", "kyo" to "きょ",
        "gya" to "ぎゃ", "gyu" to "ぎゅ", "gyo" to "ぎょ",
        "nya" to "にゃ", "nyu" to "にゅ", "nyo" to "にょ",
        "hya" to "ひゃ", "hyu" to "ひゅ", "hyo" to "ひょ",
        "bya" to "びゃ", "byu" to "びゅ", "byo" to "びょ",
        "pya" to "ぴゃ", "pyu" to "ぴゅ", "pyo" to "ぴょ",
        "mya" to "みゃ", "myu" to "みゅ", "myo" to "みょ",
        "rya" to "りゃ", "ryu" to "りゅ", "ryo" to "りょ",
        "jya" to "じゃ", "jyu" to "じゅ", "jye" to "じぇ", "jyo" to "じょ",
        "zya" to "じゃ", "zyu" to "じゅ", "zye" to "じぇ", "zyo" to "じょ",
        "dya" to "ぢゃ", "dyu" to "ぢゅ", "dyo" to "ぢょ",
        "thi" to "てぃ", "dhi" to "でぃ", "thu" to "てゅ", "dhu" to "でゅ",
        "ltu" to "っ", "xtu" to "っ",
        "lya" to "ゃ", "lyu" to "ゅ", "lyo" to "ょ",
        "xya" to "ゃ", "xyu" to "ゅ", "xyo" to "ょ",
    )

    private val TRAILING_PREFIX_CHARS: Map<String, Set<Char>> = mapOf(
        "k" to "かきくけこっ".toSet(),
        "ky" to "き".toSet(),
        "s" to "さしすせそっ".toSet(),
        "sh" to "し".toSet(),
        "sy" to "し".toSet(),
        "t" to "たちつてとっ".toSet(),
        "ts" to "つ".toSet(),
        "ty" to "ち".toSet(),
        "th" to "て".toSet(),
        "c" to "かきくけこちっ".toSet(),
        "ch" to "ち".toSet(),
        "cy" to "ち".toSet(),
        "n" to "なにぬねのん".toSet(),
        "ny" to "に".toSet(),
        "h" to "はひふへほっ".toSet(),
        "hy" to "ひ".toSet(),
        "f" to "ふっ".toSet(),
        "m" to "まみむめもっ".toSet(),
        "my" to "み".toSet(),
        "y" to "やゆよ".toSet(),
        "r" to "らりるれろっ".toSet(),
        "ry" to "り".toSet(),
        "w" to "わをうっ".toSet(),
        "g" to "がぎぐげごっ".toSet(),
        "gy" to "ぎ".toSet(),
        "z" to "ざじずぜぞっ".toSet(),
        "zy" to "じ".toSet(),
        "j" to "じっ".toSet(),
        "jy" to "じ".toSet(),
        "d" to "だぢづでどっ".toSet(),
        "dy" to "ぢ".toSet(),
        "dh" to "で".toSet(),
        "b" to "ばびぶべぼっ".toSet(),
        "by" to "び".toSet(),
        "p" to "ぱぴぷぺぽっ".toSet(),
        "py" to "ぴ".toSet(),
        "v" to "ゔっ".toSet(),
        "l" to "ぁぃぅぇぉゃゅょっ".toSet(),
        "x" to "ぁぃぅぇぉゃゅょっ".toSet(),
    )
}
