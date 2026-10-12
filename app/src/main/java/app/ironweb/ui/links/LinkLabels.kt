package app.ironweb.ui.links

/** Pure display text for links (JVM-testable). */
object LinkLabels {
    const val UNUSABLE = "This link can't be opened"

    /** User-entered title, else the domain; a YouTube link without a title reads "YouTube video …<id tail>". */
    fun title(userTitle: String, resolved: ResolvedLink): String {
        val t = userTitle.trim()
        if (t.isNotEmpty()) return t
        return when (resolved) {
            is ResolvedLink.YouTube -> "YouTube video …${resolved.ref.videoId.takeLast(5)}"
            is ResolvedLink.Web -> resolved.domain
            is ResolvedLink.Invalid -> "Unusable link"
        }
    }

    /** The small line under the title: the domain, or the raw text (shortened) for an unusable link. */
    fun source(rawUrl: String, resolved: ResolvedLink): String = when (resolved) {
        is ResolvedLink.YouTube -> "youtube.com"
        is ResolvedLink.Web -> resolved.domain
        is ResolvedLink.Invalid -> rawUrl.trim().let { if (it.length > 60) it.take(59) + "…" else it }
    }

    /** The second line of an unusable link's card (its first line already says it can't be opened). */
    fun invalidDetail(r: ResolvedLink.Invalid): String =
        if (r.reason == LinkResolver.BAD_SCHEME) "Only http and https links can be opened." else r.reason

    /** "2:05", "59:59", "1:02:03". Negative values read as 0:00. */
    fun playback(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, sec) else String.format(java.util.Locale.ROOT, "%d:%02d", m, sec)
    }

    fun resumeHint(lastPositionSec: Int): String? =
        if (lastPositionSec > 0) "Resume at ${playback(lastPositionSec)}" else null

    /** One-line preview under a link field in the editor; null for an empty field. */
    fun preview(raw: String): String? {
        if (raw.isBlank()) return null
        return when (val r = LinkResolver.resolve(raw)) {
            is ResolvedLink.YouTube ->
                if (r.ref.startSeconds > 0) "YouTube video, starts at ${playback(r.ref.startSeconds)}" else "YouTube video"
            is ResolvedLink.Web -> r.domain
            is ResolvedLink.Invalid -> r.reason
        }
    }
}
