package app.ironweb.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoProgressTest {
    @Test fun zeroDurationNeverFinished() = assertFalse(VideoProgress.isFinished(position = 100, duration = 0))
    @Test fun zeroDurationZeroPositionNotFinished() = assertFalse(VideoProgress.isFinished(position = 0, duration = 0))
    @Test fun negativeDurationNotFinished() = assertFalse(VideoProgress.isFinished(position = 10, duration = -5))
    @Test fun justUnderEightyPercentNotFinished() = assertFalse(VideoProgress.isFinished(position = 799, duration = 1000))
    @Test fun exactlyEightyPercentFinished() = assertTrue(VideoProgress.isFinished(position = 800, duration = 1000))
    @Test fun exactlyEightyPercentOddDuration() = assertTrue(VideoProgress.isFinished(position = 4, duration = 5))
    @Test fun overHundredPercentFinished() = assertTrue(VideoProgress.isFinished(position = 1300, duration = 1000))
    @Test fun startNotFinished() = assertFalse(VideoProgress.isFinished(position = 0, duration = 600))
}
