package com.ludot.service;

import static com.ludot.service.MoveValidatorTestSupport.piece;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


public class AdvanceValidationTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    @Test
    public void advanceLandingOnOwnPieceFormsBlock()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece own = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        board.place(own, new StandardPath((byte) 13));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 3), board, (byte) 3, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 13), result.resolvedDestination().get());
        assertFalse(result.blockadeToJoin().isPresent());
    }

    @Test
    public void advanceLandingOnOwnBlockadeJoinsIt()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece first = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 3, Direction.CLOCKWISE);
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(mover, new StandardPath((byte) 10));
        board.place(blockade, new StandardPath((byte) 13));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 3), board, (byte) 3, false);

        assertTrue(result.legal());
        assertSame(blockade, result.blockadeToJoin().get());
    }

    @Test
    public void advanceLandingOnOpponentIsLegalAndCaptures()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece opponent = new Piece(Colour.GREEN, (byte) 1);
        board.place(mover, new StandardPath((byte) 10));
        board.place(opponent, new StandardPath((byte) 13));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 3), board, (byte) 3, false);

        assertTrue(result.legal());
        assertSame(opponent, result.capturedPiece().get());
    }

    @Test
    public void advanceWithExactLandingOnHomeIsLegal()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new HomeStretch(Colour.RED, (byte) 4));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 1), board, (byte) 1, false);

        assertTrue(result.legal());
    }

    @Test
    public void advanceOvershootingHomeIsIllegal()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new HomeStretch(Colour.RED, (byte) 4));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 2), board, (byte) 2, false);

        assertFalse(result.legal());
    }

    @Test
    public void advanceOfPieceNotOnBoardIsIllegal()
    {
        Piece inBase = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new AdvancePiece(inBase, (byte) 3), board, (byte) 3, false);

        assertFalse(result.legal());
    }

    @Test
    public void noLegalMoveIsAlwaysLegal()
    {
        ValidationResult result = validator.validateMove(new NoLegalMove(), board, (byte) 3, false);

        assertTrue(result.legal());
        assertFalse(result.blockingPiece().isPresent());
    }

    // ------------------------------------------------------- T-3 blockade rules

    @Test
    public void opponentBlockadeOnPathYieldsPartialToAdjacentBefore()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        Blockade blockade = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        board.place(blockade, new StandardPath((byte) 12));

        // Roll 4 would carry the piece to 14, past the blockade at 12.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 4), board, (byte) 4, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 11), result.partialMoveAllowed().get());
        assertEquals(new StandardPath((byte) 11), result.resolvedDestination().get());
        assertSame(blockade.occupants().get(0), result.blockingPiece().get());
    }

    @Test
    public void landingExactlyOnOpponentBlockadeIsIllegalWithoutPartial()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        Blockade blockade = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        board.place(blockade, new StandardPath((byte) 12));

        // Roll 2 lands exactly on the blockade cell: no "past", no partial.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 2), board, (byte) 2, false);

        assertFalse(result.legal());
        assertFalse(result.partialMoveAllowed().isPresent());
        assertSame(blockade.occupants().get(0), result.blockingPiece().get());
    }

    @Test
    public void ownBlockadeOnPathDoesNotBlock()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        Blockade own = new Blockade(List.of(
            piece(Colour.RED, (byte) 2, Direction.CLOCKWISE),
            piece(Colour.RED, (byte) 3, Direction.CLOCKWISE)));
        board.place(own, new StandardPath((byte) 12));

        // T-3 restricts OPPONENTS only: own pieces jump over own blockades.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 4), board, (byte) 4, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 14), result.resolvedDestination().get());
    }
}
