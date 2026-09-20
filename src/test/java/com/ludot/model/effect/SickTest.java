package com.ludot.model.effect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;


public class SickTest
{
    @Test
    public void adjustRollHalvesRollByIntegerDivision()
    {
        Sick sick = new Sick();

        assertEquals(1, sick.adjustRoll((byte) 3));
        assertEquals(0, sick.adjustRoll((byte) 1));
    }

    @Test
    public void expiresToNormalAfterFourTurns()
    {
        Sick sick = new Sick();

        EffectState afterOne = sick.advanceTurn();
        EffectState afterTwo = afterOne.advanceTurn();
        EffectState afterThree = afterTwo.advanceTurn();
        EffectState afterFour = afterThree.advanceTurn();

        assertSame(sick, afterOne);
        assertSame(sick, afterTwo);
        assertSame(sick, afterThree);
        assertTrue(afterFour instanceof Normal);
    }
}
