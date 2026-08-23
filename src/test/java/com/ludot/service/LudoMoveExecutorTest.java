package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.effect.Normal;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.Base;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;


public class LudoMoveExecutorTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveExecutor executor = new LudoMoveExecutor();

    @Test
    public void exitPlacesPieceAtXAndSetsClockwiseDirection()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        MoveOutcome outcome = executor.execute(new MoveFrombase(piece), board);

        assertSame(piece, board.occupantAt(board.xCellFor(Colour.RED)).get());
        assertEquals(Direction.CLOCKWISE, piece.direction());
        assertEquals(new Base(), outcome.from());
        assertEquals(new StandardPath((byte) 26), outcome.to());
        assertFalse(outcome.captured().isPresent());
        assertFalse(outcome.blockadeFormed().isPresent());
    }

    @Test
    public void advanceClearsOldCellAndOccupiesNew()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        board.place(piece, new StandardPath((byte) 10));
        piece.changeDirection(Direction.CLOCKWISE);

        MoveOutcome outcome = executor.execute(new AdvancePiece(piece, (byte) 3), board);

        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
        assertSame(piece, board.occupantAt(new StandardPath((byte) 13)).get());
        assertEquals(new StandardPath((byte) 10), outcome.from());
        assertEquals(new StandardPath((byte) 13), outcome.to());
    }

    @Test
    public void captureResetsVictimAndCapturerOccupiesDestination()
    {
        Piece capturer = new Piece(Colour.RED, (byte) 1);
        Piece victim = new Piece(Colour.GREEN, (byte) 2);
        board.place(capturer, new StandardPath((byte) 10));
        board.place(victim, new StandardPath((byte) 13));
        capturer.changeDirection(Direction.CLOCKWISE);
        victim.changeDirection(Direction.CLOCKWISE);
        victim.recordCapture();

        MoveOutcome outcome = executor.execute(new AdvancePiece(capturer, (byte) 3), board);

        // T-9: the victim is fully reset and returned to base.
        assertNull(victim.direction());
        assertEquals(0, victim.captureCount());
        assertTrue(victim.state() instanceof Normal);
        assertFalse(board.positionOf(victim).isPresent());

        assertSame(capturer, board.occupantAt(new StandardPath((byte) 13)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
        assertEquals(victim, outcome.captured().get());
    }

    @Test
    public void homeArrivalFinishesPieceAndClearsSourceCell()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        board.place(piece, new HomeStretch(Colour.RED, (byte) 4));
        piece.changeDirection(Direction.CLOCKWISE);

        MoveOutcome outcome = executor.execute(new AdvancePiece(piece, (byte) 1), board);

        assertTrue(board.isAtHome(piece));
        assertTrue(board.isEmpty(new HomeStretch(Colour.RED, (byte) 4)));
        assertEquals(new Home(), outcome.to());
    }

    @Test
    public void noLegalMoveExecutesNothing()
    {
        MoveOutcome outcome = executor.execute(new NoLegalMove(), board);

        assertNull(outcome.from());
        assertNull(outcome.to());
        assertFalse(outcome.captured().isPresent());
        assertFalse(outcome.blockadeFormed().isPresent());
    }
}
