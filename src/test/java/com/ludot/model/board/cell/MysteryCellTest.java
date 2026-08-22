package com.ludot.model.board.cell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;
import com.ludot.model.position.StandardPath;


public class MysteryCellTest
{
    @Test
    public void recordHoldsPositionAndRoundsRemaining()
    {
        StandardPath position = new StandardPath((byte) 42);
        MysteryCell mysteryCell = new MysteryCell(position, (byte) 3);

        assertSame(position, mysteryCell.position());
        assertEquals(3, mysteryCell.roundsRemaining());
    }
}
