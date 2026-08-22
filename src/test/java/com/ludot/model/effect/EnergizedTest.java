package com.ludot.model.effect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;


public class EnergizedTest
{
    @Test
    public void adjustRollDoublesRoll()
    {
        Energized energized = new Energized();

        assertEquals(6, energized.adjustRoll((byte) 3));
    }

    @Test
    public void expiresToNormalAfterFourTurns()
    {
        Energized energized = new Energized();

        EffectState afterOne = energized.afterTurnsElapsed();
        EffectState afterTwo = afterOne.afterTurnsElapsed();
        EffectState afterThree = afterTwo.afterTurnsElapsed();
        EffectState afterFour = afterThree.afterTurnsElapsed();

        assertSame(energized, afterOne);
        assertSame(energized, afterTwo);
        assertSame(energized, afterThree);
        assertTrue(afterFour instanceof Normal);
    }
}
