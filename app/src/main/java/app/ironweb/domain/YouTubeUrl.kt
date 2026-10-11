package app.ironweb.domain
import java.net.URI
import java.net.URLDecoder

data class YouTubeRef(val videoId: String, val startSeconds: Int = 0)

object YouTubeUrl {
    private val ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
    private val TIME = Regex("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s?)?$")

    fun parse(raw: String): YouTubeRef? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        // Only http(s) is accepted. A scheme-less "youtu.be/ID" gets https://; anything with
        // another explicit scheme (javascript:, file:, intent:, ...) is rejected.
        val hasHttp = text.startsWith("http://", true) || text.startsWith("https://", true)
        if (!hasHttp && SCHEME.containsMatchIn(text.substringBefore('/'))) return null
        val withScheme = if (hasHttp) text else "https://$text"
        val uri = try { URI(withScheme) } catch (e: Exception) { return null }
        val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return null
        val query = parseQuery(uri.rawQuery)
        val segs = (uri.path ?: "").split('/').filter { it.isNotEmpty() }
        val id = when (host) {
            "youtu.be" -> segs.firstOrNull()
            "youtube.com", "music.youtube.com" -> when (segs.firstOrNull()) {
                "watch" -> query["v"]
                "shorts", "embed", "live" -> segs.getOrNull(1)
                else -> null
            }
            else -> return null
        }
        if (id == null || !ID.matches(id)) return null
        val fragment = parseQuery(uri.rawFragment)
        val t = query["t"] ?: query["start"] ?: fragment["t"] ?: fragment["start"]
        return YouTubeRef(id, parseTime(t))
    }

    internal fun parseTime(t: String?): Int {
        if (t.isNullOrBlank()) return 0
        val m = TIME.matchEntire(t.trim()) ?: return 0
        val (h, mi, s) = m.destructured
        if (h.isEmpty() && mi.isEmpty() && s.isEmpty()) return 0
        return (h.toIntOrNull() ?: 0) * 3600 + (mi.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)
    }

    private fun parseQuery(q: String?): Map<String, String> =
        q.orEmpty().split('&').filter { it.contains('=') }.associate {
            val (k, v) = it.split('=', limit = 2)
            URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
        }
}
