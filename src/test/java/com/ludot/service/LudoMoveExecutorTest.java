package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.effect.Normal;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.Base;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.ValidationResult;


public class LudoMoveExecutorTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();
    private final LudoMoveExecutor executor = new LudoMoveExecutor();

    private ValidationResult validate(com.ludot.model.player.action.PlayerAction action, byte roll)
    {
        return validator.validateMove(action, board, roll, false);
    }

    @Test
    public void exitPlacesPieceAtXAndKeepsTheTurnServiceDirection()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.changeDirection(Direction.COUNTERCLOCKWISE);
        MoveFrombase action = new MoveFrombase(piece);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 6), board);

        assertSame(piece, board.occupantAt(board.xCellFor(Colour.RED)).get());
        // The coin-set direction is NOT overridden by the executor.
        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());
        assertEquals(new Base(), outcome.from());
        assertEquals(new StandardPath((byte) 26), outcome.to());
        assertFalse(outcome.captured().isPresent());
        assertFalse(outcome.blockadeFormed().isPresent());
    }

    @Test
    public void advanceClearsOldCellAndOccupiesNew()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.changeDirection(Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        AdvancePiece action = new AdvancePiece(piece, (byte) 3);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 3), board);

        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
        assertSame(piece, board.occupantAt(new StandardPath((byte) 13)).get());
        assertEquals(new StandardPath((byte) 10), outcome.from());
        assertEquals(new StandardPath((byte) 13), outcome.to());
    }

    @Test
    public void captureResetsVictimAndRecordsCapturerCapture()
    {
        Piece capturer = new Piece(Colour.RED, (byte) 1);
        Piece victim = new Piece(Colour.GREEN, (byte) 2);
        capturer.changeDirection(Direction.CLOCKWISE);
        victim.changeDirection(Direction.CLOCKWISE);
        victim.recordCapture();
        victim.incrementApproachPassCount();
        board.place(capturer, new StandardPath((byte) 10));
        board.place(victim, new StandardPath((byte) 13));
        AdvancePiece action = new AdvancePiece(capturer, (byte) 3);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 3), board);

        // T-9: the victim is fully reset (approachPassCount included) and returned to base.
        assertNull(victim.direction());
        assertEquals(0, victim.captureCount());
        assertEquals(0, victim.approachPassCount());
        assertTrue(victim.state() instanceof Normal);
        assertFalse(board.positionOf(victim).isPresent());
        // M3: the capturer's capture count increments (T-7 gate).
        assertEquals(1, capturer.captureCount());

        assertSame(capturer, board.occupantAt(new StandardPath((byte) 13)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
        assertEquals(victim, outcome.captured().get());
    }

    @Test
    public void exitOntoOpponentOnXCapturesIt()
    {
        Piece opponent = new Piece(Colour.GREEN, (byte) 1);
        board.place(opponent, board.xCellFor(Colour.RED));
        Piece exiting = new Piece(Colour.RED, (byte) 1);
        exiting.changeDirection(Direction.CLOCKWISE);
        MoveFrombase action = new MoveFrombase(exiting);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 6), board);

        assertFalse(board.positionOf(opponent).isPresent());
        assertEquals(1, exiting.captureCount());
        assertSame(opponent, outcome.captured().get());
        assertSame(exiting, board.occupantAt(board.xCellFor(Colour.RED)).get());
    }

    @Test
    public void landingOnOwnPieceFormsBlockadeWithExistingFirst()
    {
        Piece mover = new Piece(Colour.RED, (byte) 1);
        Piece existing = new Piece(Colour.RED, (byte) 2);
        mover.changeDirection(Direction.CLOCKWISE);
        existing.changeDirection(Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        board.place(existing, new StandardPath((byte) 13));
        AdvancePiece action = new AdvancePiece(mover, (byte) 3);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 3), board);

        Optional<Movable> occupant = board.occupantAt(new StandardPath((byte) 13));
        assertTrue(occupant.get() instanceof Blockade);
        Blockade blockade = (Blockade) occupant.get();
        // Join order: the existing piece FIRST, the mover appended.
        assertEquals(List.of(existing, mover), blockade.occupants());
        assertSame(blockade, outcome.blockadeFormed().get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
    }

    @Test
    public void landingOnOwnBlockadeJoinsItAppendingTheMover()
    {
        Piece mover = new Piece(Colour.RED, (byte) 1);
        mover.changeDirection(Direction.CLOCKWISE);
        Piece first = new Piece(Colour.RED, (byte) 2);
        Piece second = new Piece(Colour.RED, (byte) 3);
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(mover, new StandardPath((byte) 10));
        board.place(blockade, new StandardPath((byte) 13));
        AdvancePiece action = new AdvancePiece(mover, (byte) 3);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 3), board);

        assertEquals(List.of(first, second, mover), blockade.occupants());
        assertSame(blockade, outcome.blockadeFormed().get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
    }

    @Test
    public void breakingMoveLeavesTheBlockadeAndKeepsOriginalDirection()
    {
        Piece first = new Piece(Colour.RED, (byte) 1);
        Piece second = new Piece(Colour.RED, (byte) 2);
        first.changeDirection(Direction.CLOCKWISE);
        second.changeDirection(Direction.COUNTERCLOCKWISE);
        board.place(new Blockade(List.of(first, second)), new StandardPath((byte) 10));
        AdvancePiece action = new AdvancePiece(second, (byte) 3);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 3), board);

        // second moves CCW: 10 -> 7. The stayer keeps cell 10 as a single piece.
        assertEquals(new StandardPath((byte) 7), outcome.to());
        assertSame(second, board.occupantAt(new StandardPath((byte) 7)).get());
        assertSame(first, board.occupantAt(new StandardPath((byte) 10)).get());
        assertEquals(Direction.COUNTERCLOCKWISE, second.direction());
        assertSame(second, outcome.piece());
    }

    @Test
    public void gateContinuationExecutesTheRingLandingAndCountsTheCrossing()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.changeDirection(Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 18));
        // The gate is closed (homeGateOpen=false): no capture, so the ring
        // continuation applies.
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 40));
        AdvancePiece action = new AdvancePiece(piece, (byte) 5);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 5), board);

        // No capture: the ring continuation 18+5=23 is where the piece lands,
        // and crossing the approach incremented its pass count.
        assertEquals(new StandardPath((byte) 23), outcome.to());
        assertSame(piece, board.occupantAt(new StandardPath((byte) 23)).get());
        assertEquals(1, piece.approachPassCount());
    }

    @Test
    public void homeArrivalFinishesPieceAndClearsSourceCell()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.changeDirection(Direction.CLOCKWISE);
        board.place(piece, new HomeStretch(Colour.RED, (byte) 4));
        AdvancePiece action = new AdvancePiece(piece, (byte) 1);

        MoveOutcome outcome = executor.execute(action, validate(action, (byte) 1), board);

        assertTrue(board.isAtHome(piece));
        assertTrue(board.isEmpty(new HomeStretch(Colour.RED, (byte) 4)));
        assertEquals(new Home(), outcome.to());
    }

    @Test
    public void noLegalMoveExecutesNothing()
    {
        MoveOutcome outcome = executor.execute(new NoLegalMove(),
            validate(new NoLegalMove(), (byte) 3), board);

        assertNull(outcome.from());
        assertNull(outcome.to());
        assertFalse(outcome.captured().isPresent());
        assertFalse(outcome.blockadeFormed().isPresent());
    }
}
