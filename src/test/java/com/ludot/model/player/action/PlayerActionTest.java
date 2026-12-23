package com.ludot.model.player.action;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;


public class PlayerActionTest
{
    private final Piece piece = new Piece(Colour.YELLOW, (byte) 4);

    @Test
    public void moveFrombaseHoldsPiece()
    {
        MoveFromBase action = new MoveFromBase(piece);

        assertSame(piece, action.piece());
        assertTrue(action instanceof PlayerAction);
    }

    @Test
    public void advancePieceHoldsPieceAndCells()
    {
        AdvancePiece action = new AdvancePiece(piece, (byte) 5);

        assertSame(piece, action.piece());
        assertEquals(5, action.cells());
        assertTrue(action instanceof PlayerAction);
    }

    @Test
    public void noLegalMoveInstantiates()
    {
        NoLegalMove action = new NoLegalMove();

        assertTrue(action instanceof PlayerAction);
    }
}
