package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Optional;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


public class LudoMoveValidatorTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    @Test
    public void moveFrombaseIsLegalOnASixWhenXIsEmpty()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFrombase(piece), board, (byte) 6);

        assertTrue(result.isLegal());
        assertFalse(result.blockingPiece().isPresent());
        assertFalse(result.partialMoveAllowed().isPresent());
    }

    @Test
    public void moveFrombaseIsIllegalWithoutASix()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFrombase(piece), board, (byte) 5);

        assertFalse(result.isLegal());
    }

    @Test
    public void moveFrombaseIsIllegalWhenOwnPieceSitsOnX()
    {
        Piece ownOnX = new Piece(Colour.RED, (byte) 2);
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        board.place(ownOnX, board.xCellFor(Colour.RED));

        ValidationResult result = validator.validateMove(new MoveFrombase(exiting), board, (byte) 6);

        assertFalse(result.isLegal());
        assertEquals(Optional.of(ownOnX), result.blockingPiece());
    }

    @Test
    public void moveFrombaseIsLegalWhenOpponentSitsOnX()
    {
        Piece opponentOnX = new Piece(Colour.GREEN, (byte) 1);
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        board.place(opponentOnX, board.xCellFor(Colour.RED));

        ValidationResult result = validator.validateMove(new MoveFrombase(exiting), board, (byte) 6);

        assertTrue(result.isLegal());
    }

    @Test
    public void advanceLandingOnOwnPieceIsIllegal()
    {
        Piece mover = new Piece(Colour.RED, (byte) 1);
        Piece ownBlocker = new Piece(Colour.RED, (byte) 2);
        board.place(mover, new StandardPath((byte) 10));
        board.place(ownBlocker, new StandardPath((byte) 13));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 3), board, (byte) 3);

        assertFalse(result.isLegal());
        assertEquals(Optional.of(ownBlocker), result.blockingPiece());
    }

    @Test
    public void advanceLandingOnOpponentIsLegal()
    {
        Piece mover = new Piece(Colour.RED, (byte) 1);
        Piece opponent = new Piece(Colour.GREEN, (byte) 1);
        board.place(mover, new StandardPath((byte) 10));
        board.place(opponent, new StandardPath((byte) 13));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 3), board, (byte) 3);

        assertTrue(result.isLegal());
    }

    @Test
    public void advanceWithExactLandingOnHomeIsLegal()
    {
        Piece mover = new Piece(Colour.RED, (byte) 1);
        board.place(mover, new HomeStretch(Colour.RED, (byte) 4));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 1), board, (byte) 1);

        assertTrue(result.isLegal());
    }

    @Test
    public void advanceOvershootingHomeIsIllegal()
    {
        Piece mover = new Piece(Colour.RED, (byte) 1);
        board.place(mover, new HomeStretch(Colour.RED, (byte) 4));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 2), board, (byte) 2);

        assertFalse(result.isLegal());
    }

    @Test
    public void advanceOfPieceNotOnBoardIsIllegal()
    {
        Piece inBase = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new AdvancePiece(inBase, (byte) 3), board, (byte) 3);

        assertFalse(result.isLegal());
    }

    @Test
    public void noLegalMoveIsAlwaysLegal()
    {
        ValidationResult result = validator.validateMove(new NoLegalMove(), board, (byte) 3);

        assertTrue(result.isLegal());
        assertFalse(result.blockingPiece().isPresent());
    }
}
