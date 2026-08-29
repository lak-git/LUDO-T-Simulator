package com.ludot.model.effect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;


public class BriefingTest
{
    @Test
    public void canMoveIsFalse()
    {
        assertFalse(new Briefing().canMove());
    }

    @Test
    public void notReleasedEarlyInitially()
    {
        Briefing briefing = new Briefing();

        assertFalse(briefing.isReleasedEarly());
        assertEquals(4, briefing.turnsRemaining());
        assertEquals(0, briefing.consecutiveRollCount());
    }

    @Test
    public void threeConsecutiveThreesReleaseEarly()
    {
        Briefing briefing = new Briefing();

        briefing.observeRoll((byte) 3);
        briefing.observeRoll((byte) 3);

        assertFalse(briefing.isReleasedEarly());
        assertEquals(2, briefing.consecutiveRollCount());

        briefing.observeRoll((byte) 3);

        // T-13: three consecutive rolls of three release the piece early.
        assertTrue(briefing.isReleasedEarly());
    }

    @Test
    public void nonThreeRollResetsConsecutiveCounter()
    {
        Briefing briefing = new Briefing();

        briefing.observeRoll((byte) 3);
        briefing.observeRoll((byte) 3);
        briefing.observeRoll((byte) 5);

        assertEquals(0, briefing.consecutiveRollCount());
        assertFalse(briefing.isReleasedEarly());
    }

    @Test
    public void rollValueIsReturnedUnchanged()
    {
        Briefing briefing = new Briefing();

        assertEquals(3, briefing.adjustRoll((byte) 3));
        assertEquals(5, briefing.adjustRoll((byte) 5));
    }

    @Test
    public void adjustRollIsPureAndDoesNotObserveTheRoll()
    {
        Briefing briefing = new Briefing();

        briefing.adjustRoll((byte) 3);
        briefing.adjustRoll((byte) 3);
        briefing.adjustRoll((byte) 3);

        // The triple-3 observation lives in observeRoll (turn-service hook),
        // never in adjustRoll (used by prediction too, so it must stay pure).
        assertEquals(0, briefing.consecutiveRollCount());
        assertFalse(briefing.isReleasedEarly());
    }

    @Test
    public void expiresToNormalAfterFourRounds()
    {
        Briefing briefing = new Briefing();

        EffectState afterOne = briefing.afterTurnsElapsed();
        EffectState afterTwo = afterOne.afterTurnsElapsed();
        EffectState afterThree = afterTwo.afterTurnsElapsed();
        EffectState afterFour = afterThree.afterTurnsElapsed();

        assertSame(briefing, afterOne);
        assertSame(briefing, afterTwo);
        assertSame(briefing, afterThree);
        assertTrue(afterFour instanceof Normal);
    }

    @Test
    public void releasedEarlyExitsToNormalOnNextRound()
    {
        Briefing briefing = new Briefing();

        briefing.observeRoll((byte) 3);
        briefing.observeRoll((byte) 3);
        briefing.observeRoll((byte) 3);

        assertTrue(briefing.afterTurnsElapsed() instanceof Normal);
    }
}
