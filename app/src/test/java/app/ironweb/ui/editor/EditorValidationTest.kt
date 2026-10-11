package app.ironweb.ui.editor

import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EditorValidationTest {
    @Test fun validInputHasNoErrors() =
        assertEquals(emptyList<String>(), EditorValidation.validate("Morning run", 420, 465))

    @Test fun endOfDayIsAllowed() =
        assertEquals(emptyList<String>(), EditorValidation.validate("Late study", 1380, 1440))

    @Test fun midnightStartIsAllowed() =
        assertEquals(emptyList<String>(), EditorValidation.validate("Night shift", 0, 60))

    @Test fun blankTitle() =
        assertEquals(listOf(EditorValidation.TITLE_BLANK), EditorValidation.validate("   ", 420, 465))

    @Test fun emptyTitle() =
        assertEquals(listOf(EditorValidation.TITLE_BLANK), EditorValidation.validate("", 420, 465))

    @Test fun endEqualToStart() =
        assertEquals(listOf(EditorValidation.END_NOT_AFTER_START), EditorValidation.validate("Run", 420, 420))

    @Test fun endBeforeStart() =
        assertEquals(listOf(EditorValidation.END_NOT_AFTER_START), EditorValidation.validate("Run", 480, 420))

    @Test fun negativeStart() =
        assertEquals(listOf(EditorValidation.START_BEFORE_DAY), EditorValidation.validate("Run", -15, 60))

    @Test fun endPastMidnight() =
        assertEquals(listOf(EditorValidation.END_AFTER_DAY), EditorValidation.validate("Run", 1400, 1455))

    @Test fun errorsAccumulate() {
        val errors = EditorValidation.validate(" ", 600, 500)
        assertEquals(listOf(EditorValidation.TITLE_BLANK, EditorValidation.END_NOT_AFTER_START), errors)
    }

    @Test fun messagesArePlainSentences() {
        listOf(
            EditorValidation.TITLE_BLANK, EditorValidation.END_NOT_AFTER_START,
            EditorValidation.START_BEFORE_DAY, EditorValidation.END_AFTER_DAY,
        ).forEach { assertTrue(it, it.first().isUpperCase() && it.endsWith(".")) }
    }

    private val day = LocalDate.of(2026, 10, 12)
    private fun block(id: Long, title: String, s: Int, e: Int) = Block(id, title, s, e, Category.HEALTH, Recurrence.once(day))

    @Test fun overlapWarningNamesTheOtherBlock() = assertEquals(
        "Overlaps Morning run, 07:00–07:45",
        EditorValidation.overlapWarning(430, 500, listOf(block(1, "Morning run", 420, 465)), is24h = true),
    )

    @Test fun overlapWarningIgnoresBackToBack() =
        assertNull(EditorValidation.overlapWarning(465, 500, listOf(block(1, "Morning run", 420, 465)), true))

    @Test fun overlapWarningIgnoresInvalidRange() =
        assertNull(EditorValidation.overlapWarning(500, 400, listOf(block(1, "Morning run", 420, 465)), true))

    @Test fun overlapWarningCountsMore() = assertEquals(
        "Overlaps Morning run, 07:00–07:45, and 1 more",
        EditorValidation.overlapWarning(
            400, 600, listOf(block(1, "Morning run", 420, 465), block(2, "Lecture", 540, 630)), true,
        ),
    )

    @Test fun repeatEndBeforeStartIsAnError() = assertEquals(
        EditorValidation.REPEAT_END_BEFORE_START,
        EditorValidation.validateRepeatEnd(day, day.minusDays(1)),
    )

    @Test fun repeatEndSameDayIsFine() = assertNull(EditorValidation.validateRepeatEnd(day, day))
}
