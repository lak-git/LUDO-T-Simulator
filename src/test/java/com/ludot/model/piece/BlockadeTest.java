package com.ludot.model.piece;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;


public class BlockadeTest
{
    private List<Piece> twoPieces()
    {
        return Arrays.asList(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2));
    }

    @Test
    public void holdsOccupantsInOrder()
    {
        List<Piece> pieces = twoPieces();
        Blockade blockade = new Blockade(pieces);

        assertEquals(2, blockade.occupants().size());
        assertSame(pieces.get(0), blockade.occupants().get(0));
        assertSame(pieces.get(1), blockade.occupants().get(1));
    }

    @Test
    public void sizeMatchesOccupantCount()
    {
        assertEquals(2, new Blockade(twoPieces()).size());
    }

    @Test
    public void directionDefaultsToNull()
    {
        // T-4: services resolve the blockade direction later.
        assertNull(new Blockade(twoPieces()).direction());
    }

    @Test
    public void changeDirectionIsReflected()
    {
        Blockade blockade = new Blockade(twoPieces());

        blockade.changeDirection(Direction.COUNTERCLOCKWISE);

        assertEquals(Direction.COUNTERCLOCKWISE, blockade.direction());
    }
}
