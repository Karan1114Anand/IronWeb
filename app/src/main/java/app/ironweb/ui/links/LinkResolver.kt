package app.ironweb.ui.links

import app.ironweb.domain.YouTubeRef
import app.ironweb.domain.YouTubeUrl

enum class LinkKind { YOUTUBE, WEB }

/** What a stored or typed link string means for the app. Only [YouTube] and [Web] are ever opened. */
sealed interface ResolvedLink {
    data class YouTube(val ref: YouTubeRef, val canonicalUrl: String) : ResolvedLink
    data class Web(val url: String, val domain: String) : ResolvedLink
    data class Invalid(val reason: String) : ResolvedLink
}

/**
 * Pure link classification. Only http and https are allowed; a scheme-less "example.com/page" gets
 * https://. YouTube detection is delegated to [YouTubeUrl.parse], so lookalike hosts stay web links
 * (opened in the browser, never in the embedded player).
 */
object LinkResolver {
    const val MAX_LENGTH = 2048

    const val BAD_SCHEME = "That link can't be opened. Use an http or https link."
    const val USERINFO = "Links with a username or password aren't supported"
    const val BLANK = "Enter a link"
    const val TOO_LONG = "That link is too long"
    const val BAD_HOST = "That link has no valid web address"
    const val BAD_CHAR = "That link has an invalid character"

    private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val PORT_AFTER_HOST = Regex("^\\d{1,5}(?:[/?#].*)?$", RegexOption.DOT_MATCHES_ALL)

    fun resolve(raw: String): ResolvedLink {
        val text = raw.trim()
        if (text.isEmpty()) return ResolvedLink.Invalid(BLANK)
        if (text.length > MAX_LENGTH) return ResolvedLink.Invalid(TOO_LONG)
        if (text.any { it.code < 0x20 || it.code == 0x7F }) return ResolvedLink.Invalid(BAD_SCHEME)
        // Browsers treat '\' like '/', Android's Uri does not: the shown domain and the opened host could
        // disagree (e.g. "https://youtube.com\@evil.com"). No legitimate link needs one.
        if ('\\' in text) return ResolvedLink.Invalid(BAD_CHAR)

        val url = normalizeScheme(text) ?: return ResolvedLink.Invalid(BAD_SCHEME)
        val afterScheme = url.substringAfter("://")
        // Same delimiters as android.net.Uri, so the displayed domain is the host the intent goes to.
        val authority = afterScheme.takeWhile { it != '/' && it != '?' && it != '#' }
        if ('@' in authority) return ResolvedLink.Invalid(USERINFO)
        val host = hostOf(authority) ?: return ResolvedLink.Invalid(BAD_HOST)

        YouTubeUrl.parse(url)?.let { return ResolvedLink.YouTube(it, canonical(it)) }
        return ResolvedLink.Web(url, host.lowercase().removePrefix("www."))
    }

    fun kindOf(link: ResolvedLink): LinkKind? = when (link) {
        is ResolvedLink.YouTube -> LinkKind.YOUTUBE
        is ResolvedLink.Web -> LinkKind.WEB
        is ResolvedLink.Invalid -> null
    }

    /** The URL to hand to a browser intent, or null when the link must never be opened. */
    fun openableUrl(raw: String): String? = when (val r = resolve(raw)) {
        is ResolvedLink.YouTube -> r.canonicalUrl
        is ResolvedLink.Web -> r.url
        is ResolvedLink.Invalid -> null
    }

    fun canonical(ref: YouTubeRef): String =
        "https://www.youtube.com/watch?v=${ref.videoId}" + if (ref.startSeconds > 0) "&t=${ref.startSeconds}" else ""

    /** Lowercases an http(s) scheme, prepends https:// when there is none, or returns null for any other scheme. */
    private fun normalizeScheme(text: String): String? {
        val m = SCHEME.find(text) ?: return "https://$text"
        val scheme = m.groupValues[1]
        val rest = text.substring(m.range.last + 1)
        return when {
            (scheme.equals("http", true) || scheme.equals("https", true)) && rest.startsWith("//") ->
                scheme.lowercase() + ":" + rest
            // "example.com:8080/path" is a scheme-less host with a port, not a scheme.
            '.' in scheme && PORT_AFTER_HOST.matches(rest) -> "https://$text"
            else -> null
        }
    }

    /** The host of [authority] (port stripped), or null when it is empty or not a plausible host name. */
    private fun hostOf(authority: String): String? {
        if (authority.startsWith("[")) {
            val end = authority.indexOf(']')
            if (end < 2) return null
            val ip = authority.substring(1, end)
            return ip.takeIf { s -> s.all { it.isLetterOrDigit() || it == ':' || it == '.' } }?.let { "[$it]" }
        }
        val host = authority.substringBefore(':')
        val port = authority.substringAfter(':', "")
        if (authority.contains(':') && (port.isEmpty() || !port.all { it.isDigit() })) return null
        if (host.isEmpty() || host.startsWith('.') || host.contains("..")) return null
        if (!host.all { it.isLetterOrDigit() || it == '-' || it == '.' || it == '_' }) return null
        return host
    }
}
