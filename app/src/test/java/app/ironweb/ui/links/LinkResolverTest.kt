package app.ironweb.ui.links

import app.ironweb.domain.YouTubeRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkResolverTest {
    private val id = "dQw4w9WgXcQ"

    private fun yt(raw: String) = LinkResolver.resolve(raw) as ResolvedLink.YouTube
    private fun web(raw: String) = LinkResolver.resolve(raw) as ResolvedLink.Web
    private fun assertInvalid(raw: String) =
        assertTrue("expected Invalid for <$raw>", LinkResolver.resolve(raw) is ResolvedLink.Invalid)

    // ---- YouTube forms
    @Test fun watch() {
        val r = yt("https://www.youtube.com/watch?v=$id")
        assertEquals(YouTubeRef(id, 0), r.ref)
        assertEquals("https://www.youtube.com/watch?v=$id", r.canonicalUrl)
    }
    @Test fun shortLink() = assertEquals(YouTubeRef(id, 0), yt("https://youtu.be/$id").ref)
    @Test fun shorts() = assertEquals(YouTubeRef(id, 0), yt("https://youtube.com/shorts/$id").ref)
    @Test fun schemeLessYoutube() = assertEquals(id, yt("youtu.be/$id").ref.videoId)
    @Test fun startSeconds() {
        val r = yt("https://www.youtube.com/watch?v=$id&t=120")
        assertEquals(120, r.ref.startSeconds)
        assertEquals("https://www.youtube.com/watch?v=$id&t=120", r.canonicalUrl)
    }
    @Test fun startMinutesSeconds() = assertEquals(125, yt("https://youtu.be/$id?t=2m5s").ref.startSeconds)
    @Test fun kindOfYoutube() = assertEquals(LinkKind.YOUTUBE, LinkResolver.kindOf(LinkResolver.resolve("https://youtu.be/$id")))

    // ---- Web
    @Test fun plainDomainGetsHttps() {
        val r = web("example.com/page")
        assertEquals("https://example.com/page", r.url)
        assertEquals("example.com", r.domain)
    }
    @Test fun httpKept() = assertEquals("http://example.com/a", web("http://example.com/a").url)
    @Test fun httpsKept() = assertEquals("https://example.com/a?b=1", web("https://example.com/a?b=1").url)
    @Test fun wwwStrippedFromDomain() = assertEquals("example.com", web("https://www.example.com/x").domain)
    @Test fun uppercaseSchemeNormalized() {
        val r = web("HTTPS://Example.com/Path")
        assertEquals("https://Example.com/Path", r.url)
        assertEquals("example.com", r.domain)
    }
    @Test fun whitespaceAndNewlinesTrimmed() = assertEquals("https://example.com/a", web("  \n https://example.com/a \n").url)
    @Test fun kindOfWeb() = assertEquals(LinkKind.WEB, LinkResolver.kindOf(LinkResolver.resolve("example.com")))
    @Test fun lookalikeYoutubeHostsAreWeb() {
        val a = web("https://youtube.com.evil.com/watch?v=$id")
        assertEquals("youtube.com.evil.com", a.domain)
        val b = web("https://notyoutube.com/watch?v=$id")
        assertEquals("notyoutube.com", b.domain)
    }
    @Test fun punycodeDomainShownAsGiven() = assertEquals("xn--mnchen-3ya.de", web("https://xn--mnchen-3ya.de/").domain)
    @Test fun portKeptInUrlNotDomain() = assertEquals("example.com", web("https://example.com:8443/x").domain)

    // ---- Invalid
    @Test fun blank() { assertInvalid(""); assertInvalid("   \n ") }
    @Test fun javascriptScheme() { assertInvalid("javascript:alert(1)"); assertInvalid("JavaScript:alert(1)") }
    @Test fun fileScheme() = assertInvalid("file:///etc/passwd")
    @Test fun intentScheme() = assertInvalid("intent://scan/#Intent;scheme=zxing;end")
    @Test fun contentScheme() = assertInvalid("content://com.android.contacts/contacts")
    @Test fun dataScheme() = assertInvalid("data:text/html,<script>alert(1)</script>")
    @Test fun otherSchemes() { assertInvalid("ftp://example.com/x"); assertInvalid("mailto:a@b.com"); assertInvalid("market://details?id=x") }
    @Test fun userinfoRejected() {
        val r = LinkResolver.resolve("https://user:secret@example.com/x")
        assertEquals(ResolvedLink.Invalid("Links with a username or password aren't supported"), r)
        assertInvalid("https://user@youtube.com/watch?v=$id")
        assertInvalid("example.com@evil.com")
    }
    @Test fun hostWithSpaceRejected() = assertInvalid("https://exa mple.com/")
    @Test fun emptyHostRejected() { assertInvalid("https:///path"); assertInvalid("https://") }
    @Test fun tooLongRejected() = assertInvalid("https://example.com/" + "a".repeat(2049))
    @Test fun justUnderLimitAccepted() { web("https://example.com/" + "a".repeat(2000)) }
    // ---- Backslash / authority confusion (Android's Uri ends the authority only at / ? #)
    @Test fun backslashUserinfoTrickRejected() {
        assertInvalid("https://youtube.com\\@evil.com/x")
        assertInvalid("https://evil.com\\@youtube.com/watch?v=$id")
    }
    @Test fun backslashInPathRejected() = assertInvalid("https://example.com/a\\b")
    @Test fun backslashReason() =
        assertEquals(ResolvedLink.Invalid(LinkResolver.BAD_CHAR), LinkResolver.resolve("https://example.com/a\\b"))

    /** Host as Android's Uri sees it: authority up to the first / ? #, userinfo before the last '@', port stripped. */
    private fun androidStyleHost(url: String): String {
        val authority = url.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }
        return authority.substringAfterLast('@').substringBefore(':').lowercase().removePrefix("www.")
    }

    @Test fun displayedDomainMatchesAndroidStyleHost() {
        val table = listOf(
            "example.com/page", "https://www.example.com/x", "HTTPS://Example.com/Path", "http://example.com:8080/a?b=c#d",
            "https://youtube.com.evil.com/watch?v=$id", "https://notyoutube.com/", "https://xn--mnchen-3ya.de/",
            "example.com:8443", "https://sub.domain.example.org?q=1", "https://example.com#frag",
            "https://youtube.com\\@evil.com/x", "https://evil.com\\@youtube.com/watch?v=$id", "https://a@b.com", "example.com@evil.com",
        )
        for (raw in table) {
            val r = LinkResolver.resolve(raw)
            if (r is ResolvedLink.Web) assertEquals("domain for <$raw>", androidStyleHost(r.url), r.domain)
        }
    }
}
