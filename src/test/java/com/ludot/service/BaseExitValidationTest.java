package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.service.result.ValidationResult;


public class BaseExitValidationTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    @Test
    public void moveFrombaseIsLegalOnASixWhenXIsEmpty()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFromBase(piece), board, (byte) 6, false);

        assertTrue(result.legal());
        assertFalse(result.blockingPiece().isPresent());
        assertEquals(board.xCellFor(Colour.RED), result.resolvedDestination().get());
        assertFalse(result.capturedPiece().isPresent());
        assertFalse(result.blockadeToJoin().isPresent());
    }

    @Test
    public void moveFrombaseIsIllegalWithoutASix()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFromBase(piece), board, (byte) 5, false);

        assertFalse(result.legal());
    }

    @Test
    public void moveFrombaseOntoOwnSinglePieceFormsBlock()
    {
        Piece ownOnX = new Piece(Colour.RED, (byte) 2);
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        board.place(ownOnX, board.xCellFor(Colour.RED));

        ValidationResult result = validator.validateMove(new MoveFromBase(exiting), board, (byte) 6, false);

        // T-3 extension: own piece on X means block formation, not an illegal exit.
        assertTrue(result.legal());
        assertEquals(board.xCellFor(Colour.RED), result.resolvedDestination().get());
        assertFalse(result.blockadeToJoin().isPresent());
    }

    @Test
    public void moveFrombaseOntoOwnBlockadeJoinsIt()
    {
        Piece first = new Piece(Colour.RED, (byte) 2);
        Piece second = new Piece(Colour.RED, (byte) 3);
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(blockade, board.xCellFor(Colour.RED));
        Piece exiting = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFromBase(exiting), board, (byte) 6, false);

        assertTrue(result.legal());
        assertSame(blockade, result.blockadeToJoin().get());
    }

    @Test
    public void moveFrombaseOntoOpponentSinglePieceCaptures()
    {
        Piece opponentOnX = new Piece(Colour.GREEN, (byte) 1);
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        board.place(opponentOnX, board.xCellFor(Colour.RED));

        ValidationResult result = validator.validateMove(new MoveFromBase(exiting), board, (byte) 6, false);

        assertTrue(result.legal());
        assertSame(opponentOnX, result.capturedPiece().get());
    }

    @Test
    public void moveFrombaseOntoOpponentBlockadeIsIllegalWithoutPartial()
    {
        Blockade blockade = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        board.place(blockade, board.xCellFor(Colour.RED));
        Piece exiting = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFromBase(exiting), board, (byte) 6, false);

        assertFalse(result.legal());
        assertFalse(result.partialMoveAllowed().isPresent());
        assertFalse(result.resolvedDestination().isPresent());
        assertSame(blockade.occupants().get(0), result.blockingPiece().get());
    }
}
