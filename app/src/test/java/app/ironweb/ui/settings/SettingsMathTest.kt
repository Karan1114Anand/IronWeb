package app.ironweb.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SettingsMathTest {
    @Test fun backupFileName() = assertEquals("ironweb-backup-20261012.json", BackupFileName.forDate(LocalDate.of(2026, 10, 12)))
    @Test fun backupFileNamePadsSingleDigits() = assertEquals("ironweb-backup-20260102.json", BackupFileName.forDate(LocalDate.of(2026, 1, 2)))

    @Test fun multiplierRoundsToStep() {
        assertEquals(1.3, SettingsMath.multiplier(1.2999999), 0.0)
        assertEquals(0.7, SettingsMath.multiplier(0.7000001), 0.0)
        assertEquals(1.1, SettingsMath.multiplier(1.14), 0.0)
        assertEquals(1.2, SettingsMath.multiplier(1.16), 0.0)
    }

    @Test fun multiplierClamps() {
        assertEquals(0.5, SettingsMath.multiplier(0.1), 0.0)
        assertEquals(2.0, SettingsMath.multiplier(9.0), 0.0)
        assertEquals(0.5, SettingsMath.multiplier(-3.0), 0.0)
    }

    @Test fun multiplierLabel() {
        assertEquals("1.0x", SettingsMath.multiplierLabel(1.0))
        assertEquals("1.5x", SettingsMath.multiplierLabel(1.5000001))
        assertEquals("0.5x", SettingsMath.multiplierLabel(0.0))
    }

    @Test fun bonusClamp() {
        assertEquals(0, SettingsMath.weeklyBonus(-5f))
        assertEquals(200, SettingsMath.weeklyBonus(450f))
        assertEquals(70, SettingsMath.weeklyBonus(69.6f))
        assertEquals(0, SettingsMath.weeklyBonus(0f))
    }

    @Test fun fileSizeGuard() {
        assertEquals(true, SettingsMath.isTooLarge(20L * 1024 * 1024 + 1))
        assertEquals(false, SettingsMath.isTooLarge(20L * 1024 * 1024))
    }
}
