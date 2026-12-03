package com.adlen.sonora.extensions

/**
 * Where the store files an extension: a fixed, neutral list defined by the app. An author
 * declares one (`category` in the manifest or the index); the app checks it against the declared
 * actions ([fits]) and files it under [OTHER] when it does not fit or is unknown. An extension
 * that provides downloads is always under [TOOLS]. Free `tags` are shown and searched, never
 * filtered on.
 */
enum class Category(val key: String) {
    LYRICS("lyrics"),
    PLAYBACK("playback"),
    LIBRARY("library"),
    DISCOVERY("discovery"),
    STATS("stats"),
    LOOK("look"),
    SOCIAL("social"),
    TOOLS("tools"),
    OTHER("other");

    /** The actions one of which an extension needs to be filed here (empty: any extension fits). */
    val needs: Set<Action>
        get() = when (this) {
            LYRICS -> setOf(Action.LYRICS_PROVIDE, Action.TRACKINFO_PROVIDE)
            PLAYBACK -> setOf(Action.PLAYBACK_CONTROL, Action.PLAYBACK_QUEUE, Action.PLAYBACK_EVENTS, Action.AUDIO_SOURCE, Action.PLAYER_BUTTONS)
            LIBRARY -> setOf(Action.LIBRARY_READ, Action.LIBRARY_WRITE, Action.PLAYLISTS_WRITE)
            DISCOVERY -> setOf(Action.HOME_SECTIONS, Action.SEARCH_PROVIDE, Action.SPOTIFY_CATALOG)
            STATS -> setOf(Action.PLAYBACK_EVENTS, Action.LIBRARY_READ)
            LOOK -> Action.BLOCKS + Action.WEBVIEW_PAGE
            SOCIAL -> setOf(Action.NETWORK, Action.LIBRARY_READ, Action.SPOTIFY_CATALOG)
            TOOLS, OTHER -> emptySet()
        }

    /** Whether an extension declaring [actions] may be filed here. */
    fun fits(actions: Set<Action>): Boolean = needs.isEmpty() || needs.any { it in actions }

    companion object {
        /** The keys of the first store (before this list), read as their nearest category. */
        private val OLD = mapOf("audio-source" to PLAYBACK, "player" to PLAYBACK, "spotify" to LIBRARY, "downloads" to TOOLS)

        fun of(key: String): Category? = entries.firstOrNull { it.key == key } ?: OLD[key]

        /**
         * Where an extension declaring [declared] and [actions] is filed: [TOOLS] when it provides
         * downloads, else the declared category when it is known and [fits], else [OTHER].
         */
        fun of(declared: String?, actions: Set<Action>): Category = when {
            Action.DOWNLOAD_SOURCE in actions -> TOOLS
            else -> declared?.let(::of)?.takeIf { it.fits(actions) } ?: OTHER
        }
    }
}

/**
 * Sonora's version names, compared like semantic versions: `2.0.2` > `2.0.2-beta.4-dev` >
 * `2.0.2-beta.4` > `2.0.1`. Missing parts count as 0 (`2.1` = `2.1.0`).
 */
object AppVersion {
    private val FORMAT = Regex("^v?(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?$")

    data class Parsed(val core: List<Int>, val pre: List<String>)

    fun parse(s: String): Parsed? {
        val m = FORMAT.matchEntire(s.trim()) ?: return null
        val core = (1..3).map { m.groupValues[it].ifEmpty { "0" }.toIntOrNull() ?: return null }
        val pre = m.groupValues[4].takeIf { it.isNotEmpty() }?.split('.').orEmpty()
        return Parsed(core, pre)
    }

    /** Negative when [a] is older than [b]; an unreadable version counts as the oldest. */
    fun compare(a: String, b: String): Int {
        val x = parse(a) ?: return if (parse(b) == null) 0 else -1
        val y = parse(b) ?: return 1
        for (i in 0..2) x.core[i].compareTo(y.core[i]).let { if (it != 0) return it }
        // A release is newer than its pre-releases.
        if (x.pre.isEmpty() || y.pre.isEmpty()) return y.pre.size.coerceAtMost(1) - x.pre.size.coerceAtMost(1)
        for (i in 0 until minOf(x.pre.size, y.pre.size)) {
            val p = x.pre[i]; val q = y.pre[i]
            val pn = p.toIntOrNull(); val qn = q.toIntOrNull()
            val c = when {
                pn != null && qn != null -> pn.compareTo(qn)
                pn != null -> -1
                qn != null -> 1
                else -> p.compareTo(q)
            }
            if (c != 0) return c
        }
        return x.pre.size.compareTo(y.pre.size)
    }

    /** Whether [app] is [min] or newer; no minimum, or an app version that cannot be read: yes. */
    fun atLeast(app: String, min: String?): Boolean =
        min.isNullOrBlank() || parse(app) == null || compare(app, min) >= 0
}

