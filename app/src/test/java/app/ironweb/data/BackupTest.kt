package app.ironweb.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private fun block(id: Long = 1, start: Int = 60, end: Int = 120, cat: String = "STUDY", rec: String = "DAILY", sd: String = "2026-10-01") =
        BlockDto(id, "Study", start, end, cat, "notes \"q\" é", 10, rec, sd, "2026-12-31", true)

    private fun rich() = BackupFile(
        blocks = listOf(block(1), block(2, 300, 400, "WORK", "WEEKLY")),
        completions = listOf(CompletionDto(1, "2026-10-02", 1_760_000_000_000L), CompletionDto(2, "2026-10-02", 5L)),
        links = listOf(
            LinkDto(7, 1, "https://youtu.be/dQw4w9WgXcQ", "YOUTUBE", "Vid", "note", 95, "2026-10-03"),
            LinkDto(8, 2, "https://example.com", "WEB", "", "", 0, null),
        ),
        dayRecords = listOf(DayRecordDto("2026-10-02", 2, 2, 40, 15)),
        weekRecords = listOf(WeekRecordDto("2026-09-28", 0.8333333333333334, 12)),
        badges = listOf(BadgeDto("FIRST_BLOCK", "2026-10-02")),
        quests = listOf(QuestDto("2026-10-02", 0, "COMPLETE_BLOCKS", 3), QuestDto("2026-10-02", 1, "FINISH_VIDEO", 1)),
        settings = SettingsDto("SUNDAY", false, mapOf("STUDY" to 1.5, "WORK" to 0.5), 5, 400, 1300, 50, true, false),
    )

    private fun enc(f: BackupFile) = Backup.encode(f)
    private fun assertFails(json: String) {
        val r = Backup.decode(json)
        assertTrue("expected failure for: $json", r.isFailure)
        assertTrue(r.exceptionOrNull()!!.message.orEmpty().isNotBlank())
    }
    private fun assertFails(f: BackupFile) = assertFails(enc(f))

    @Test fun roundTrip() {
        val f = rich()
        assertEquals(f, Backup.decode(enc(f)).getOrThrow())
    }

    @Test fun settingsRoundTripThroughDomain() {
        val s = Settings(sound = true, weeklyBonusMax = 33)
        assertEquals(s, s.toDto().toSettings())
    }

    @Test fun malformedInputs() {
        assertFails("")
        assertFails("   ")
        assertFails("{")
        assertFails("not json")
        val good = enc(rich())
        assertFails(good.substring(0, good.length / 2))
        assertFails("[]")
    }

    @Test fun wrongFieldTypes() {
        assertFails(enc(rich()).replace("\"startMinute\":60", "\"startMinute\":\"sixty\""))
        assertFails("""{"version":"one","blocks":[],"completions":[],"links":[],"dayRecords":[],"weekRecords":[],"badges":[],"quests":[]}""")
        assertFails("""{"version":1,"blocks":{},"completions":[],"links":[],"dayRecords":[],"weekRecords":[],"badges":[],"quests":[]}""")
    }

    @Test fun versionMustBeOne() {
        assertFails(rich().copy(version = 99))
        assertFails(rich().copy(version = 0))
        assertTrue(Backup.decode(enc(rich().copy(version = 99))).exceptionOrNull()!!.message!!.contains("99"))
    }

    @Test fun invalidBlocks() {
        assertFails(rich().copy(blocks = listOf(block(start = 100, end = 100))))
        assertFails(rich().copy(blocks = listOf(block(start = 200, end = 100))))
        assertFails(rich().copy(blocks = listOf(block(start = -1, end = 100))))
        assertFails(rich().copy(blocks = listOf(block(start = 1400, end = 1441))))
        assertFails(rich().copy(blocks = listOf(block(cat = "MAGIC")), completions = emptyList(), links = emptyList()))
        assertFails(rich().copy(blocks = listOf(block(rec = "HOURLY")), completions = emptyList(), links = emptyList()))
        assertFails(rich().copy(blocks = listOf(block(id = 0)), completions = emptyList(), links = emptyList()))
    }

    @Test fun danglingReferences() {
        assertFails(rich().copy(completions = listOf(CompletionDto(99, "2026-10-02", 1))))
        assertFails(rich().copy(links = listOf(LinkDto(1, 99, "https://x.y", "WEB", ""))))
    }

    @Test fun duplicateKeys() {
        val f = rich()
        assertFails(f.copy(blocks = listOf(block(1), block(1))))
        assertFails(f.copy(completions = f.completions + f.completions.first()))
        assertFails(f.copy(links = f.links + f.links.first()))
        assertFails(f.copy(dayRecords = f.dayRecords + f.dayRecords))
        assertFails(f.copy(weekRecords = f.weekRecords + f.weekRecords))
        assertFails(f.copy(badges = f.badges + f.badges))
        assertFails(f.copy(quests = f.quests + f.quests.first()))
    }

    @Test fun malformedDates() {
        val f = rich()
        assertFails(f.copy(blocks = listOf(block(sd = "2026-13-01"))))
        assertFails(f.copy(completions = listOf(CompletionDto(1, "yesterday", 1))))
        assertFails(f.copy(links = listOf(f.links[0].copy(finishedDate = "2026-02-30"))))
        assertFails(f.copy(dayRecords = listOf(f.dayRecords[0].copy(date = "10/02/2026"))))
        assertFails(f.copy(weekRecords = listOf(f.weekRecords[0].copy(weekStart = ""))))
        assertFails(f.copy(badges = listOf(f.badges[0].copy(unlockedDate = "x"))))
        assertFails(f.copy(quests = listOf(f.quests[0].copy(date = "x"))))
    }

    @Test fun unknownEnumNames() {
        val f = rich()
        assertFails(f.copy(quests = listOf(f.quests[0].copy(type = "NOPE"))))
        assertFails(f.copy(badges = listOf(f.badges[0].copy(key = "NOPE"))))
        assertFails(f.copy(links = listOf(f.links[0].copy(type = "FTP"))))
        assertFails(f.copy(settings = f.settings.copy(weekStart = "FUNDAY")))
        assertFails(f.copy(settings = f.settings.copy(multipliers = mapOf("MAGIC" to 1.0))))
    }

    @Test fun unknownFieldsIgnored() {
        val json = enc(rich())
            .replaceFirst("{", "{\"extra\":{\"a\":1},")
            .replace("\"title\":\"Study\"", "\"title\":\"Study\",\"future\":[1,2]")
        assertEquals(rich(), Backup.decode(json).getOrThrow())
    }

    @Test fun multipliersClampedAndMissingFallBack() {
        val f = rich().copy(settings = SettingsDto(multipliers = mapOf("STUDY" to 9.0, "WORK" to 0.0, "HEALTH" to -3.0)))
        val s = Backup.decode(enc(f)).getOrThrow().settings.toSettings()
        assertEquals(2.0, s.multipliers.getValue(app.ironweb.domain.Category.STUDY), 0.0)
        assertEquals(0.5, s.multipliers.getValue(app.ironweb.domain.Category.WORK), 0.0)
        assertEquals(0.5, s.multipliers.getValue(app.ironweb.domain.Category.HEALTH), 0.0)
        assertEquals(1.0, s.multipliers.getValue(app.ironweb.domain.Category.PERSONAL), 0.0)
    }

    @Test fun missingOptionalSettingsFallBack() {
        val json = enc(rich()).replace(Regex("\"settings\":\\{.*?\\}\\}"), "\"settings\":{}}")
        val s = Backup.decode(json).getOrThrow().settings.toSettings()
        assertEquals(Settings(), s)
    }

    @Test fun emptyBackupIsValid() {
        val f = BackupFile(blocks = emptyList(), completions = emptyList(), links = emptyList(), dayRecords = emptyList(),
            weekRecords = emptyList(), badges = emptyList(), quests = emptyList())
        assertEquals(f, Backup.decode(enc(f)).getOrThrow())
    }
}
