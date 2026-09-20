package com.ludot.service;

import static com.ludot.service.MoveValidatorTestSupport.piece;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


public class BlockadeMoveValidationTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    private Blockade blockadeOfTwoAt(Colour colour, byte cell)
    {
        Blockade blockade = new Blockade(List.of(
            piece(colour, (byte) 1, Direction.CLOCKWISE),
            piece(colour, (byte) 2, Direction.CLOCKWISE)));
        board.place(blockade, new StandardPath(cell));
        return blockade;
    }

    @Test
    public void blockadeMemberLeavesUsingItsOriginalDirection()
    {
        Piece first = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        board.place(new Blockade(List.of(first, second)), new StandardPath((byte) 10));

        // The leaver's own direction (CCW) rules: 10 CCW 3 -> 7.
        ValidationResult result = validator.validateMove(new AdvancePiece(first, (byte) 3), board, (byte) 3, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 7), result.resolvedDestination().get());
    }

    @Test
    public void moveBlockadeSplitsTheRollAndUsesLongestDistanceDirection()
    {
        // Red blockade at 10: CCW remaining (42+6=48) beats CW (10+6=16) -> CCW.
        Blockade blockade = blockadeOfTwoAt(Colour.RED, (byte) 10);

        // Roll 4 / 2 occupants = 2 steps: 10 CCW -> 8.
        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 4), board, (byte) 4, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 8), result.resolvedDestination().get());
    }

    @Test
    public void moveBlockadeWithRollSmallerThanSizeIsIllegal()
    {
        Blockade blockade = blockadeOfTwoAt(Colour.RED, (byte) 10);

        // Roll 1 / 2 = 0 steps: the block does not move.
        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 1), board, (byte) 1, false);

        assertFalse(result.legal());
    }

    @Test
    public void moveBlockadeOntoEqualSizeOpponentBlockadeIsLegal()
    {
        Blockade mover = blockadeOfTwoAt(Colour.RED, (byte) 10);
        Blockade target = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        board.place(target, new StandardPath((byte) 8));

        // 4/2 = 2 steps CCW -> 8, where an equal-size blockade sits (T-8).
        ValidationResult result = validator.validateMove(new MoveBlockade(mover, (byte) 4), board, (byte) 4, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 8), result.resolvedDestination().get());
    }

    @Test
    public void moveBlockadeOntoUnequalOpponentBlockadeIsIllegal()
    {
        Blockade mover = blockadeOfTwoAt(Colour.RED, (byte) 10);
        Blockade target = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2),
            new Piece(Colour.GREEN, (byte) 3)));
        board.place(target, new StandardPath((byte) 8));

        // Unequal sizes: landing exactly on it is invalid, no partial (Q2).
        ValidationResult result = validator.validateMove(new MoveBlockade(mover, (byte) 4), board, (byte) 4, false);

        assertFalse(result.legal());
        assertFalse(result.partialMoveAllowed().isPresent());
    }

    @Test
    public void moveBlockadeEntersStretchOnlyWhenEveryParticipantCaptured()
    {
        Blockade fullyCaptured = new Blockade(List.of(
            piece(Colour.RED, (byte) 1, Direction.CLOCKWISE),
            piece(Colour.RED, (byte) 2, Direction.CLOCKWISE)));
        fullyCaptured.occupants().forEach(Piece::recordCapture);
        // On the approach cell the CW/CCW distances tie -> CLOCKWISE; steps 2
        // from the approach enter the stretch at offset 1.
        board.place(fullyCaptured, new StandardPath((byte) 20));

        // 4/2 = 2 steps CW: 2 past the approach -> HS(1).
        ValidationResult result = validator.validateMove(new MoveBlockade(fullyCaptured, (byte) 4), board, (byte) 4, false);

        assertTrue(result.legal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 1), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void moveBlockadeEntersTheStretchWithTheGateOpenWithoutCaptures()
    {
        Blockade uncaptured = new Blockade(List.of(
            piece(Colour.RED, (byte) 1, Direction.CLOCKWISE),
            piece(Colour.RED, (byte) 2, Direction.CLOCKWISE)));
        board.place(uncaptured, new StandardPath((byte) 20));

        // 4/2 = 2 steps CW: 2 past the approach -> HS(1); the open gate waives
        // the every-participant-captured requirement.
        ValidationResult result = validator.validateMove(new MoveBlockade(uncaptured, (byte) 4), board, (byte) 4,
            true);

        assertTrue(result.legal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 1), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    @Test
    public void moveBlockadeWithUncapturedParticipantContinuesOnTheRing()
    {
        Blockade notAllCaptured = new Blockade(List.of(
            piece(Colour.RED, (byte) 1, Direction.CLOCKWISE),
            piece(Colour.RED, (byte) 2, Direction.CLOCKWISE)));
        notAllCaptured.occupants().get(0).recordCapture();
        board.place(notAllCaptured, new StandardPath((byte) 20));
        // The gate is closed (homeGateOpen=false): not everyone captured ->
        // ring continuation 20+2=22.
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 40));

        // 4/2 = 2 steps CW would enter the stretch, but not everyone captured:
        // ring continuation 20+2=22.
        ValidationResult result = validator.validateMove(new MoveBlockade(notAllCaptured, (byte) 4), board, (byte) 4, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 22), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }
}
