package com.ludot.service;

import static com.ludot.service.MoveValidatorTestSupport.piece;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


public class HomeGateValidationTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    @Test
    public void uncapturedClockwisePieceContinuesOnTheRingPastTheApproach()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 18));
        // Board occupancy no longer matters: only the gate flag and the
        // piece's own captures decide (homeGateOpen=false here).
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 40));

        // 5 steps would enter HS(2), but the piece has no capture: ring 18+5=23.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 23), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void openGateLetsAnUncapturedClockwisePieceEnterTheStretch()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 18));

        // No capture, but the T-7 home gate is open: 5 steps enter HS(2).
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, true);

        assertTrue(result.legal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 2), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void openGateStillRequiresASecondPassForUncapturedCounterclockwisePieces()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        board.place(mover, new StandardPath((byte) 22));

        // Gate open, but approachPassCount is 0: the CCW piece still needs its
        // second approach pass -> ring continuation 22-5=17.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, true);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 17), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void openGateAdmitsACounterclockwisePieceOnItsSecondPassWithoutACapture()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        mover.incrementApproachPassCount();
        board.place(mover, new StandardPath((byte) 22));

        // Second pass + open gate (no capture needed): 5 CCW steps enter HS(2).
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, true);

        assertTrue(result.legal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 2), result.resolvedDestination().get());
    }

    @Test
    public void capturedClockwisePieceEntersTheStretch()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        mover.recordCapture();
        board.place(mover, new StandardPath((byte) 18));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, false);

        assertTrue(result.legal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 2), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void counterclockwiseFirstApproachPassContinuesOnTheRing()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        board.place(mover, new StandardPath((byte) 22));

        // 5 CCW steps would enter HS(2); approachPassCount is 0 -> ring 22-5=17.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 17), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void counterclockwiseSecondApproachPassEntersTheStretch()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        mover.recordCapture();
        mover.incrementApproachPassCount();
        board.place(mover, new StandardPath((byte) 22));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, false);

        assertTrue(result.legal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 2), result.resolvedDestination().get());
    }

    @Test
    public void landingExactlyOnApproachCountsAsCrossing()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 18));

        // 2 steps land exactly on approach 20: still a ring cell, but a crossing.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 2), board, (byte) 2, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 20), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }
}
