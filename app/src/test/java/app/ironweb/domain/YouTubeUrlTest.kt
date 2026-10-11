package app.ironweb.domain
import org.junit.Assert.*
import org.junit.Test

class YouTubeUrlTest {
    private val id = "dQw4w9WgXcQ"
    @Test fun watchUrl() = assertEquals(YouTubeRef(id, 0), YouTubeUrl.parse("https://www.youtube.com/watch?v=$id"))
    @Test fun shortUrl() = assertEquals(YouTubeRef(id, 0), YouTubeUrl.parse("https://youtu.be/$id"))
    @Test fun shorts() = assertEquals(YouTubeRef(id, 0), YouTubeUrl.parse("https://youtube.com/shorts/$id"))
    @Test fun mobileHost() = assertEquals(YouTubeRef(id, 0), YouTubeUrl.parse("https://m.youtube.com/watch?v=$id"))
    @Test fun noScheme() = assertEquals(YouTubeRef(id, 0), YouTubeUrl.parse("youtu.be/$id"))
    @Test fun secondsStart() = assertEquals(120, YouTubeUrl.parse("https://www.youtube.com/watch?v=$id&t=120")!!.startSeconds)
    @Test fun secondsWithS() = assertEquals(90, YouTubeUrl.parse("https://youtu.be/$id?t=90s")!!.startSeconds)
    @Test fun minutesSeconds() = assertEquals(125, YouTubeUrl.parse("https://youtu.be/$id?t=2m5s")!!.startSeconds)
    @Test fun hoursMinutesSeconds() = assertEquals(3723, YouTubeUrl.parse("https://youtu.be/$id?t=1h2m3s")!!.startSeconds)
    @Test fun fragmentStart() = assertEquals(30, YouTubeUrl.parse("https://youtu.be/$id#t=30")!!.startSeconds)
    @Test fun extraParamsIgnored() = assertEquals(id, YouTubeUrl.parse("https://www.youtube.com/watch?list=PL1&v=$id&index=2")!!.videoId)
    @Test fun badTimeIsZero() = assertEquals(0, YouTubeUrl.parse("https://youtu.be/$id?t=abc")!!.startSeconds)
    @Test fun lookalikeHostRejected() { assertNull(YouTubeUrl.parse("https://youtube.com.evil.com/watch?v=$id")); assertNull(YouTubeUrl.parse("https://notyoutube.com/watch?v=$id")) }
    @Test fun badSchemesRejected() { assertNull(YouTubeUrl.parse("javascript:alert(1)")); assertNull(YouTubeUrl.parse("file:///etc/passwd")) }
    @Test fun badIdRejected() { assertNull(YouTubeUrl.parse("https://youtu.be/short")); assertNull(YouTubeUrl.parse("https://www.youtube.com/watch")) }
    @Test fun blankRejected() { assertNull(YouTubeUrl.parse("")); assertNull(YouTubeUrl.parse("   ")) }
    @Test fun nonYoutubeRejected() = assertNull(YouTubeUrl.parse("https://example.com/watch?v=$id"))
    @Test fun malformedEncodingIsNullNotThrow() = assertNull(YouTubeUrl.parse("https://youtu.be/$id?t=%zz"))
}
