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

        EffectState afterOne = energized.advanceTurn();
        EffectState afterTwo = afterOne.advanceTurn();
        EffectState afterThree = afterTwo.advanceTurn();
        EffectState afterFour = afterThree.advanceTurn();

        assertSame(energized, afterOne);
        assertSame(energized, afterTwo);
        assertSame(energized, afterThree);
        assertTrue(afterFour instanceof Normal);
    }
}
