package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


public class LudoMoveValidatorTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    private static Piece piece(Colour colour, byte index, Direction direction)
    {
        Piece piece = new Piece(colour, index);
        piece.changeDirection(direction);
        return piece;
    }

    // ------------------------------------------------------------ base exits

    @Test
    public void moveFrombaseIsLegalOnASixWhenXIsEmpty()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFrombase(piece), board, (byte) 6, false);

        assertTrue(result.isLegal());
        assertFalse(result.blockingPiece().isPresent());
        assertEquals(board.xCellFor(Colour.RED), result.resolvedDestination().get());
        assertFalse(result.capturedPiece().isPresent());
        assertFalse(result.blockadeToJoin().isPresent());
    }

    @Test
    public void moveFrombaseIsIllegalWithoutASix()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFrombase(piece), board, (byte) 5, false);

        assertFalse(result.isLegal());
    }

    @Test
    public void moveFrombaseOntoOwnSinglePieceFormsBlock()
    {
        Piece ownOnX = new Piece(Colour.RED, (byte) 2);
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        board.place(ownOnX, board.xCellFor(Colour.RED));

        ValidationResult result = validator.validateMove(new MoveFrombase(exiting), board, (byte) 6, false);

        // T-3 extension: own piece on X means block formation, not an illegal exit.
        assertTrue(result.isLegal());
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

        ValidationResult result = validator.validateMove(new MoveFrombase(exiting), board, (byte) 6, false);

        assertTrue(result.isLegal());
        assertSame(blockade, result.blockadeToJoin().get());
    }

    @Test
    public void moveFrombaseOntoOpponentSinglePieceCaptures()
    {
        Piece opponentOnX = new Piece(Colour.GREEN, (byte) 1);
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        board.place(opponentOnX, board.xCellFor(Colour.RED));

        ValidationResult result = validator.validateMove(new MoveFrombase(exiting), board, (byte) 6, false);

        assertTrue(result.isLegal());
        assertSame(opponentOnX, result.capturedPiece().get());
    }

    @Test
    public void moveFrombaseOntoOpponentBlockadeIsIllegalWithoutPartial()
    {
        Blockade blockade = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        board.place(blockade, board.xCellFor(Colour.RED));
        Piece exiting = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new MoveFrombase(exiting), board, (byte) 6, false);

        assertFalse(result.isLegal());
        assertFalse(result.partialMoveAllowed().isPresent());
        assertFalse(result.resolvedDestination().isPresent());
        assertSame(blockade.occupants().get(0), result.blockingPiece().get());
    }

    // ------------------------------------------------------- single advances

    @Test
    public void advanceLandingOnOwnPieceFormsBlock()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece own = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        board.place(own, new StandardPath((byte) 13));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 3), board, (byte) 3, false);

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
        assertSame(opponent, result.capturedPiece().get());
    }

    @Test
    public void advanceWithExactLandingOnHomeIsLegal()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new HomeStretch(Colour.RED, (byte) 4));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 1), board, (byte) 1, false);

        assertTrue(result.isLegal());
    }

    @Test
    public void advanceOvershootingHomeIsIllegal()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new HomeStretch(Colour.RED, (byte) 4));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 2), board, (byte) 2, false);

        assertFalse(result.isLegal());
    }

    @Test
    public void advanceOfPieceNotOnBoardIsIllegal()
    {
        Piece inBase = new Piece(Colour.RED, (byte) 1);

        ValidationResult result = validator.validateMove(new AdvancePiece(inBase, (byte) 3), board, (byte) 3, false);

        assertFalse(result.isLegal());
    }

    @Test
    public void noLegalMoveIsAlwaysLegal()
    {
        ValidationResult result = validator.validateMove(new NoLegalMove(), board, (byte) 3, false);

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertFalse(result.isLegal());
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

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 14), result.resolvedDestination().get());
    }

    // ------------------------------------------------------------- T-7 gate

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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 2), result.resolvedDestination().get());
    }

    @Test
    public void capturedClockwisePieceEntersTheStretch()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        mover.recordCapture();
        board.place(mover, new StandardPath((byte) 18));

        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 5), board, (byte) 5, false);

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
        assertEquals(new HomeStretch(Colour.RED, (byte) 2), result.resolvedDestination().get());
    }

    @Test
    public void landingExactlyOnApproachCountsAsCrossing()
    {
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 18));

        // 2 steps land exactly on approach 20: still a ring cell, but a crossing.
        ValidationResult result = validator.validateMove(new AdvancePiece(mover, (byte) 2), board, (byte) 2, false);

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 20), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    // ----------------------------------------------------- T-5 breaking moves

    @Test
    public void blockadeMemberLeavesUsingItsOriginalDirection()
    {
        Piece first = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        board.place(new Blockade(List.of(first, second)), new StandardPath((byte) 10));

        // The leaver's own direction (CCW) rules: 10 CCW 3 -> 7.
        ValidationResult result = validator.validateMove(new AdvancePiece(first, (byte) 3), board, (byte) 3, false);

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 7), result.resolvedDestination().get());
    }

    // ---------------------------------------------------- moving blockades (T-4)

    private Blockade blockadeOfTwoAt(Colour colour, byte cell)
    {
        Blockade blockade = new Blockade(List.of(
            piece(colour, (byte) 1, Direction.CLOCKWISE),
            piece(colour, (byte) 2, Direction.CLOCKWISE)));
        board.place(blockade, new StandardPath(cell));
        return blockade;
    }

    @Test
    public void moveBlockadeSplitsTheRollAndUsesLongestDistanceDirection()
    {
        // Red blockade at 10: CCW remaining (42+6=48) beats CW (10+6=16) -> CCW.
        Blockade blockade = blockadeOfTwoAt(Colour.RED, (byte) 10);

        // Roll 4 / 2 occupants = 2 steps: 10 CCW -> 8.
        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 4), board, (byte) 4, false);

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 8), result.resolvedDestination().get());
    }

    @Test
    public void moveBlockadeWithRollSmallerThanSizeIsIllegal()
    {
        Blockade blockade = blockadeOfTwoAt(Colour.RED, (byte) 10);

        // Roll 1 / 2 = 0 steps: the block does not move.
        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 1), board, (byte) 1, false);

        assertFalse(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertFalse(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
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

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 22), result.resolvedDestination().get());
        assertTrue(result.crossesApproach());
    }

    // ---------------------------------------------------------- M4 state effects

    @Test
    public void sickPieceHalvesTheRollBeforeResolving()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new com.ludot.model.effect.Sick());
        board.place(piece, new StandardPath((byte) 10));

        // Roll 5 / 2 = 2 cells: 10 -> 12.
        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 5), board, (byte) 5, false);

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 12), result.resolvedDestination().get());
    }

    @Test
    public void sickPieceWithARollThatHalvesToZeroIsInvalid()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new com.ludot.model.effect.Sick());
        board.place(piece, new StandardPath((byte) 10));

        // Roll 1 / 2 = 0 cells: the advance is invalid.
        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 1), board, (byte) 1, false);

        assertFalse(result.isLegal());
    }

    @Test
    public void energizedPieceDoublesTheRollBeforeResolving()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new com.ludot.model.effect.Energized());
        board.place(piece, new StandardPath((byte) 10));

        // Roll 3 * 2 = 6 cells: 10 -> 16.
        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 3), board, (byte) 3, false);

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 16), result.resolvedDestination().get());
    }

    @Test
    public void briefingPieceCannotAdvance()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new com.ludot.model.effect.Briefing());
        board.place(piece, new StandardPath((byte) 10));

        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 3), board, (byte) 3, false);

        assertFalse(result.isLegal());
    }

    @Test
    public void blockadeWithABriefingOccupantCannotMove()
    {
        Piece first = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        second.applyEffect(new com.ludot.model.effect.Briefing());
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(blockade, new StandardPath((byte) 10));

        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 4), board, (byte) 4, false);

        assertFalse(result.isLegal());
    }

    @Test
    public void blockadeMoveRollIsNeverAdjustedByEffects()
    {
        Piece first = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        first.applyEffect(new com.ludot.model.effect.Energized());
        second.applyEffect(new com.ludot.model.effect.Energized());
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(blockade, new StandardPath((byte) 10));

        // Even energized occupants do not double the block roll: 6 / 2 = 3
        // steps (not 6) — CCW from 10 -> 7 (10 - 3).
        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 6), board, (byte) 6, false);

        assertTrue(result.isLegal());
        assertEquals(new StandardPath((byte) 7), result.resolvedDestination().get());
    }
}
