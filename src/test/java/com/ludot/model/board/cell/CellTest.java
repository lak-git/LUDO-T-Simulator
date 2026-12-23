package com.ludot.model.board.cell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;


public class CellTest
{
    @Test
    public void cellStartsEmpty()
    {
        Cell cell = new Cell();

        assertTrue(cell.isEmpty());
        assertFalse(cell.occupant().isPresent());
    }

    @Test
    public void placePutsOccupantInCell()
    {
        Cell cell = new Cell();
        Piece piece = new Piece(Colour.RED, (byte) 1);

        cell.place(piece);

        assertFalse(cell.isEmpty());
        assertEquals(piece, cell.occupant().get());
    }

    @Test
    public void placeReplacesExistingOccupant()
    {
        Cell cell = new Cell();
        Piece first = new Piece(Colour.RED, (byte) 1);
        Piece second = new Piece(Colour.RED, (byte) 2);

        cell.place(first);
        cell.place(second);

        assertEquals(second, cell.occupant().get());
    }

    @Test
    public void clearEmptiesCell()
    {
        Cell cell = new Cell();
        cell.place(new Piece(Colour.BLUE, (byte) 3));

        cell.clear();

        assertTrue(cell.isEmpty());
        assertFalse(cell.occupant().isPresent());
    }
}
