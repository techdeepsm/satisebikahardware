package com.satisebika.hardware.core.updater

/** Plain rules for in-app updates, kept apart from Android so they can be tested. */
object UpdateRules {
    /** The public GitHub project that publishes both apps' releases. */
    const val REPOSITORY = "techdeepsm/satisebikahardware"

    /** Only files under this address are ever downloaded. */
    const val DOWNLOAD_PREFIX = "https://github.com/$REPOSITORY/releases/download/"

    /** "v1.2.6" or "1.2.6" as numbers; null for anything else, such as "0.1.0-dev". */
    fun parse(version: String): List<Int>? {
        val plain = version.trim().removePrefix("v").removePrefix("V")
        if (plain.isEmpty() || plain.any { !(it.isDigit() || it == '.') }) return null
        val parts = plain.split('.')
        if (parts.size > 4) return null
        return parts.map { it.toIntOrNull() ?: return null }
    }

    /** True when [latest] is a later version than [current]. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parse(latest) ?: return false
        val b = parse(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Only signed release builds with a plain version number update themselves. */
    fun canSelfUpdate(versionName: String, debug: Boolean): Boolean = !debug && parse(versionName) != null

    /** The download must be one of this project's release files, over https. */
    fun isTrustedDownload(url: String): Boolean =
        url.startsWith(DOWNLOAD_PREFIX) && ".." !in url && '?' !in url && '#' !in url
}
