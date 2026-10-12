package app.ironweb.ui.links

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkLabelsTest {
    private val yt = LinkResolver.resolve("https://youtu.be/dQw4w9WgXcQ?t=125")
    private val web = LinkResolver.resolve("https://www.example.com/a")
    private val bad = LinkResolver.resolve("javascript:alert(1)")

    @Test fun userTitleWins() = assertEquals("Lecture 3", LinkLabels.title("  Lecture 3 ", yt))
    @Test fun youtubeWithoutTitle() = assertEquals("YouTube video …WgXcQ", LinkLabels.title("", yt))
    @Test fun webWithoutTitleIsDomain() = assertEquals("example.com", LinkLabels.title(" ", web))
    @Test fun invalidWithoutTitle() = assertEquals("Unusable link", LinkLabels.title("", bad))
    @Test fun sources() {
        assertEquals("youtube.com", LinkLabels.source("x", yt))
        assertEquals("example.com", LinkLabels.source("x", web))
        assertEquals("javascript:alert(1)", LinkLabels.source("javascript:alert(1)", bad))
        assertEquals(60, LinkLabels.source("a".repeat(100), bad).length)
    }
    @Test fun invalidDetail() {
        assertEquals("Only http and https links can be opened.", LinkLabels.invalidDetail(bad as ResolvedLink.Invalid))
        assertEquals(LinkResolver.USERINFO, LinkLabels.invalidDetail(LinkResolver.resolve("https://a:b@x.com") as ResolvedLink.Invalid))
    }
    @Test fun playbackFormats() {
        assertEquals("0:00", LinkLabels.playback(0))
        assertEquals("0:00", LinkLabels.playback(-3))
        assertEquals("2:05", LinkLabels.playback(125))
        assertEquals("59:59", LinkLabels.playback(3599))
        assertEquals("1:02:03", LinkLabels.playback(3723))
    }
    @Test fun resumeHint() {
        assertNull(LinkLabels.resumeHint(0))
        assertEquals("Resume at 2:05", LinkLabels.resumeHint(125))
    }
    @Test fun previews() {
        assertNull(LinkLabels.preview("  "))
        assertEquals("YouTube video, starts at 2:05", LinkLabels.preview("https://youtu.be/dQw4w9WgXcQ?t=2m5s"))
        assertEquals("YouTube video", LinkLabels.preview("youtu.be/dQw4w9WgXcQ"))
        assertEquals("example.com", LinkLabels.preview("example.com/page"))
        assertEquals(LinkResolver.BAD_SCHEME, LinkLabels.preview("file:///etc/passwd"))
    }
}
