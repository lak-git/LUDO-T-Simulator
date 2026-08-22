package com.ludot.model.board;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class FourPlayerBoardTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();

    @Test
    public void xCellForReturnsExpectedCells()
    {
        assertEquals(new StandardPath((byte) 0), board.xCellFor(Colour.YELLOW));
        assertEquals(new StandardPath((byte) 13), board.xCellFor(Colour.BLUE));
        assertEquals(new StandardPath((byte) 26), board.xCellFor(Colour.RED));
        assertEquals(new StandardPath((byte) 39), board.xCellFor(Colour.GREEN));
    }

    @Test
    public void approachCellForReturnsExpectedCells()
    {
        assertEquals(new StandardPath((byte) 46), board.approachCellFor(Colour.YELLOW));
        assertEquals(new StandardPath((byte) 7), board.approachCellFor(Colour.BLUE));
        assertEquals(new StandardPath((byte) 20), board.approachCellFor(Colour.RED));
        assertEquals(new StandardPath((byte) 33), board.approachCellFor(Colour.GREEN));
    }

    @Test
    public void placeAndQueryOnStandardPath()
    {
        StandardPath position = new StandardPath((byte) 10);
        Piece piece = new Piece(Colour.RED, (byte) 1);

        assertTrue(board.isEmpty(position));

        board.place(piece, position);

        assertFalse(board.isEmpty(position));
        assertTrue(board.occupantAt(position).isPresent());
        assertSame(piece, board.occupantAt(position).get());

        board.clear(position);

        assertTrue(board.isEmpty(position));
        assertFalse(board.occupantAt(position).isPresent());
    }

    @Test
    public void placeAndQueryOnHomeStretch()
    {
        HomeStretch position = new HomeStretch(Colour.GREEN, (byte) 2);
        Piece piece = new Piece(Colour.GREEN, (byte) 3);

        assertTrue(board.isEmpty(position));

        board.place(piece, position);

        assertFalse(board.isEmpty(position));
        assertSame(piece, board.occupantAt(position).get());

        board.clear(position);

        assertTrue(board.isEmpty(position));
    }

    @Test
    public void placeReplacesExistingOccupant()
    {
        StandardPath position = new StandardPath((byte) 5);
        Piece first = new Piece(Colour.BLUE, (byte) 1);
        Piece second = new Piece(Colour.BLUE, (byte) 2);

        board.place(first, position);
        board.place(second, position);

        assertSame(second, board.occupantAt(position).get());
    }

    @Test
    public void baseAndHomeHaveNoOccupant()
    {
        assertTrue(board.isEmpty(new Base()));
        assertTrue(board.isEmpty(new Home()));
        assertFalse(board.occupantAt(new Base()).isPresent());
        assertFalse(board.occupantAt(new Home()).isPresent());
    }

    @Test
    public void mysteryCellDefaultsToNullUntilSpawned()
    {
        assertNull(board.currentMysteryCell());
    }

    @Test
    public void mysteryCellCanBeUpdatedAndReadBack()
    {
        MysteryCell mysteryCell = new MysteryCell(new StandardPath((byte) 30), (byte) 4);

        board.updateMysteryCell(mysteryCell);

        assertSame(mysteryCell, board.currentMysteryCell());
    }
}
