package app.ironweb.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelsTest {
    @Test fun xpToAdvanceLevel1() = assertEquals(100, Levels.xpToAdvance(1))
    @Test fun xpToAdvanceLevel2() = assertEquals(283, Levels.xpToAdvance(2))
    @Test fun xpToAdvanceLevel3() = assertEquals(520, Levels.xpToAdvance(3))

    @Test fun infoZero() = assertEquals(LevelInfo(1, "Initiate", 0, 100), Levels.info(0))
    @Test fun info99StillLevelOne() = assertEquals(1, Levels.info(99).level)
    @Test fun info100IsApprentice() = assertEquals(LevelInfo(2, "Apprentice", 0, 283), Levels.info(100))
    @Test fun info383IsLevelThree() = assertEquals(3, Levels.info(383).level)
    @Test fun infoNegativeIsLevelOne() = assertEquals(1, Levels.info(-5).level)
    @Test fun infoHugeIsIronweaver() = assertEquals("Ironweaver", Levels.info(1_000_000).title)
    @Test fun fractionOfFifty() = assertEquals(0.5f, Levels.info(50).fraction, 1e-6f)
}
