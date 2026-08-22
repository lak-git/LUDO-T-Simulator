package com.ludot.model.effect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;


public class NormalTest
{
    @Test
    public void adjustRollPassesRollThroughUnchanged()
    {
        Normal normal = new Normal();

        assertEquals(1, normal.adjustRoll((byte) 1));
        assertEquals(6, normal.adjustRoll((byte) 6));
    }

    @Test
    public void canMoveIsTrue()
    {
        assertTrue(new Normal().canMove());
    }

    @Test
    public void afterTurnsElapsedReturnsSameInstance()
    {
        Normal normal = new Normal();

        assertSame(normal, normal.afterTurnsElapsed());
    }
}
