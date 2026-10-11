package app.ironweb.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test fun afternoon24h() = assertEquals("14:05", TimeFormat.format(14 * 60 + 5, true))
    @Test fun afternoon12h() = assertEquals("2:05 PM", TimeFormat.format(14 * 60 + 5, false))
    @Test fun midnightStart24h() = assertEquals("00:00", TimeFormat.format(0, true))
    @Test fun midnightStart12h() = assertEquals("12:00 AM", TimeFormat.format(0, false))
    @Test fun midnightEnd24h() = assertEquals("24:00", TimeFormat.format(1440, true))
    @Test fun midnightEnd12h() = assertEquals("12:00 AM", TimeFormat.format(1440, false))
    @Test fun noon12h() = assertEquals("12:00 PM", TimeFormat.format(720, false))
    @Test fun morningPadded24h() = assertEquals("09:30", TimeFormat.format(570, true))
    @Test fun morning12h() = assertEquals("9:30 AM", TimeFormat.format(570, false))
    @Test fun fiveAm24h() = assertEquals("05:00", TimeFormat.format(300, true))
    @Test fun fiveAm12h() = assertEquals("5:00 AM", TimeFormat.format(300, false))
    @Test fun afterNoon24h() = assertEquals("12:05", TimeFormat.format(725, true))
    @Test fun afterNoon12h() = assertEquals("12:05 PM", TimeFormat.format(725, false))
    @Test fun lastMinute24h() = assertEquals("23:59", TimeFormat.format(1439, true))
    @Test fun lastMinute12h() = assertEquals("11:59 PM", TimeFormat.format(1439, false))
    @Test fun range24h() = assertEquals("09:00–10:30", TimeFormat.range(540, 630, true))
    @Test fun range12h() = assertEquals("9:00 AM–10:30 AM", TimeFormat.range(540, 630, false))
    @Test fun spokenRange() = assertEquals("09:00 to 10:30", TimeFormat.spokenRange(540, 630, true))

    @Test fun durationMinutesOnly() = assertEquals("45 min", TimeFormat.duration(45))
    @Test fun durationWholeHours() = assertEquals("2 h", TimeFormat.duration(120))
    @Test fun durationMixed() = assertEquals("1 h 30 min", TimeFormat.duration(90))
    @Test fun durationZero() = assertEquals("0 min", TimeFormat.duration(0))
    @Test fun durationNegativeClampsToZero() = assertEquals("0 min", TimeFormat.duration(-5))
}
