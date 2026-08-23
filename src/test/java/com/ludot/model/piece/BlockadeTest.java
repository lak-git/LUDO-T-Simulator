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

    // ---------- M3: mutable join order + formation sequence ----------

    @Test
    public void addOccupantAppendsInJoinOrder()
    {
        Blockade blockade = new Blockade(twoPieces());
        Piece third = new Piece(Colour.GREEN, (byte) 3);

        blockade.addOccupant(third);

        assertEquals(3, blockade.size());
        assertSame(third, blockade.occupants().get(2));
        // The first-joined piece stays at index 0 (T-6 stayer).
        assertEquals((byte) 1, blockade.occupants().get(0).index);
    }

    @Test
    public void removeOccupantKeepsTheRemainingOrder()
    {
        List<Piece> pieces = twoPieces();
        Blockade blockade = new Blockade(pieces);
        Piece third = new Piece(Colour.GREEN, (byte) 3);
        blockade.addOccupant(third);

        blockade.removeOccupant(pieces.get(0));

        assertEquals(2, blockade.size());
        assertSame(pieces.get(1), blockade.occupants().get(0));
        assertSame(third, blockade.occupants().get(1));
    }

    @Test
    public void formationSequenceDefaultsToZeroAndIsSettable()
    {
        Blockade blockade = new Blockade(twoPieces());

        assertEquals(0, blockade.formationSequence());

        blockade.setFormationSequence((byte) 7);
        assertEquals(7, blockade.formationSequence());
    }
}
