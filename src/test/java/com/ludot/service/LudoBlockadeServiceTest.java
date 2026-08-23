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
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;


public class LudoBlockadeServiceTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoBlockadeService service =
        new LudoBlockadeService(new LudoMoveValidator(), new LudoMoveExecutor());

    private static Piece piece(Colour colour, byte index, Direction direction)
    {
        Piece piece = new Piece(colour, index);
        piece.changeDirection(direction);
        return piece;
    }

    private static Blockade blockade(Colour colour, Direction direction, byte... indices)
    {
        List<Piece> occupants = new java.util.ArrayList<>();
        for (byte index : indices)
        {
            occupants.add(piece(colour, index, direction));
        }
        return new Blockade(occupants);
    }

    private static Player playerOf(List<Piece> pieces)
    {
        return new AIPlayer(pieces.get(0).colour, pieces, new RedStrategy());
    }

    @Test
    public void blockadeAtFindsOnlyBlockades()
    {
        Blockade blockade = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(blockade, new StandardPath((byte) 10));

        assertSame(blockade, service.blockadeAt(new StandardPath((byte) 10), board).get());
        assertFalse(service.blockadeAt(new StandardPath((byte) 11), board).isPresent());
    }

    @Test
    public void moveBlockadeSplitsSixAcrossThreeOccupants()
    {
        // 6 / 3 = 2 steps. Red blockade at 10: CCW remaining (48) beats CW (16) -> CCW -> 8.
        Blockade blockade = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2, (byte) 3);
        board.place(blockade, new StandardPath((byte) 10));

        MoveOutcome outcome = service.moveBlockade(blockade, (byte) 6, board, Colour.RED, false);

        assertEquals(new StandardPath((byte) 10), outcome.from());
        assertEquals(new StandardPath((byte) 8), outcome.to());
        assertSame(blockade, board.occupantAt(new StandardPath((byte) 8)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
        assertEquals(Direction.COUNTERCLOCKWISE, blockade.direction());
    }

    @Test
    public void moveBlockadeEntersTheStretchWhenTheHomeGateIsOpen()
    {
        // Uncaptured 2-piece blockade on the approach: the open gate waives the
        // all-captured requirement. 4/2 = 2 steps CW (distances tie) -> HS(1).
        Blockade blockade = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(blockade, new StandardPath((byte) 20));

        MoveOutcome outcome = service.moveBlockade(blockade, (byte) 4, board, Colour.RED, true);

        assertEquals(new HomeStretch(Colour.RED, (byte) 1), outcome.to());
        assertSame(blockade, board.occupantAt(new HomeStretch(Colour.RED, (byte) 1)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 20)));
    }

    @Test
    public void moveBlockadeSplitsFiveAcrossTwoOccupantsWithRemainderLost()
    {
        // 5 / 2 = 2 steps (remainder lost).
        Blockade blockade = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(blockade, new StandardPath((byte) 10));

        MoveOutcome outcome = service.moveBlockade(blockade, (byte) 5, board, Colour.RED, false);

        assertEquals(new StandardPath((byte) 8), outcome.to());
    }

    @Test
    public void moveBlockadeWithRollSmallerThanSizeDoesNotMove()
    {
        Blockade blockade = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(blockade, new StandardPath((byte) 10));

        MoveOutcome outcome = service.moveBlockade(blockade, (byte) 1, board, Colour.RED, false);

        assertNull(outcome.from());
        assertNull(outcome.to());
        assertSame(blockade, board.occupantAt(new StandardPath((byte) 10)).get());
    }

    @Test
    public void moveBlockadeDirectionComesFromTheMemberWithLongestRemainingDistance()
    {
        // The members' own directions are ignored: only the geometric distance rules.
        Blockade blockade = new Blockade(List.of(
            piece(Colour.RED, (byte) 1, Direction.CLOCKWISE),
            piece(Colour.RED, (byte) 2, Direction.COUNTERCLOCKWISE)));
        // Cell 5: CW to approach 20 = 15+6 = 21; CCW = (5-20) mod 52 + 6 = 43 -> CCW wins.
        board.place(blockade, new StandardPath((byte) 5));

        MoveOutcome outcome = service.moveBlockade(blockade, (byte) 4, board, Colour.RED, false);

        // 2 steps CCW from 5 -> 3.
        assertEquals(new StandardPath((byte) 3), outcome.to());
        assertEquals(Direction.COUNTERCLOCKWISE, blockade.direction());
    }

    @Test
    public void moveBlockadeMergesWithOwnSinglePiece()
    {
        Blockade mover = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(mover, new StandardPath((byte) 10));
        Piece own = piece(Colour.RED, (byte) 3, Direction.CLOCKWISE);
        board.place(own, new StandardPath((byte) 8));

        MoveOutcome outcome = service.moveBlockade(mover, (byte) 4, board, Colour.RED, false);

        assertTrue(outcome.blockadeFormed().isPresent());
        Blockade merged = outcome.blockadeFormed().get();
        assertEquals(List.of(own, mover.occupants().get(0), mover.occupants().get(1)), merged.occupants());
        assertSame(merged, board.occupantAt(new StandardPath((byte) 8)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
    }

    @Test
    public void moveBlockadeCapturesOpponentSinglePieceWithEveryParticipantCounting()
    {
        Blockade mover = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(mover, new StandardPath((byte) 10));
        Piece victim = piece(Colour.GREEN, (byte) 1, Direction.CLOCKWISE);
        board.place(victim, new StandardPath((byte) 8));

        MoveOutcome outcome = service.moveBlockade(mover, (byte) 4, board, Colour.RED, false);

        assertSame(victim, outcome.captured().get());
        assertNull(victim.direction());
        assertEquals(0, victim.captureCount());
        for (Piece participant : mover.occupants())
        {
            assertEquals(1, participant.captureCount());
        }
        assertFalse(board.positionOf(victim).isPresent());
        assertSame(mover, board.occupantAt(new StandardPath((byte) 8)).get());
    }

    @Test
    public void moveBlockadeCapturesEqualSizeOpponentBlockade()
    {
        Blockade mover = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(mover, new StandardPath((byte) 10));
        Blockade target = blockade(Colour.GREEN, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(target, new StandardPath((byte) 8));

        MoveOutcome outcome = service.moveBlockade(mover, (byte) 4, board, Colour.RED, false);

        // T-8: the equal-size target is captured; every participant counts a capture.
        assertSame(target, outcome.capturedBlockade().get());
        for (Piece victim : target.occupants())
        {
            assertNull(victim.direction());
            assertEquals(0, victim.captureCount());
        }
        for (Piece participant : mover.occupants())
        {
            assertEquals(1, participant.captureCount());
        }
        assertSame(mover, board.occupantAt(new StandardPath((byte) 8)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
    }

    @Test
    public void moveBlockadeBlockedByOpponentBlockadeStopsAdjacentBefore()
    {
        Blockade mover = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(mover, new StandardPath((byte) 10));
        Blockade blocker = blockade(Colour.GREEN, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(blocker, new StandardPath((byte) 8));

        // 6/2 = 3 steps CCW: 9, then 8 (blocked) -> partial to 9.
        MoveOutcome outcome = service.moveBlockade(mover, (byte) 6, board, Colour.RED, false);

        assertEquals(new StandardPath((byte) 9), outcome.to());
        assertSame(mover, board.occupantAt(new StandardPath((byte) 9)).get());
        assertTrue(board.isEmpty(new StandardPath((byte) 10)));
    }

    @Test
    public void forceBreakChoosesTheOldestBlockade()
    {
        Blockade oldest = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2);
        board.place(oldest, new StandardPath((byte) 10));
        Blockade newer = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 3, (byte) 4);
        board.place(newer, new StandardPath((byte) 30));
        Piece leaver = oldest.occupants().get(1);
        Player player = playerOf(List.of(
            oldest.occupants().get(0), oldest.occupants().get(1),
            newer.occupants().get(0), newer.occupants().get(1)));

        List<MoveOutcome> outcomes = service.forceBreak(player, board);

        // Only the oldest breaks; its single leaver moves 6/1 = 6 cells CW: 10 -> 16.
        assertEquals(1, outcomes.size());
        assertEquals(leaver, outcomes.get(0).piece());
        assertEquals(new StandardPath((byte) 10), outcomes.get(0).from());
        assertEquals(new StandardPath((byte) 16), outcomes.get(0).to());
        // The stayer (first-joined) still occupies cell 10.
        assertSame(oldest.occupants().get(0), board.occupantAt(new StandardPath((byte) 10)).get());
        assertSame(newer, board.occupantAt(new StandardPath((byte) 30)).get());
    }

    @Test
    public void forceBreakLeavesLastJoinedFirstAndSplitsSixAmongLeavers()
    {
        Blockade blockade = blockade(Colour.RED, Direction.CLOCKWISE, (byte) 1, (byte) 2, (byte) 3, (byte) 4);
        board.place(blockade, new StandardPath((byte) 10));
        Player player = playerOf(blockade.occupants());

        List<MoveOutcome> outcomes = service.forceBreak(player, board);

        // LIFO leave order: R4, R3, R2; each moves 6/3 = 2 cells CW: 10 -> 12.
        assertEquals(3, outcomes.size());
        assertEquals((byte) 4, outcomes.get(0).piece().index);
        assertEquals((byte) 3, outcomes.get(1).piece().index);
        assertEquals((byte) 2, outcomes.get(2).piece().index);
        for (MoveOutcome outcome : outcomes)
        {
            assertEquals(new StandardPath((byte) 10), outcome.from());
            assertEquals(new StandardPath((byte) 12), outcome.to());
        }
        // The stayer (first-joined R1) remains on cell 10 with its direction intact.
        Piece stayer = blockade.occupants().get(0);
        assertSame(stayer, board.occupantAt(new StandardPath((byte) 10)).get());
        assertEquals(Direction.CLOCKWISE, stayer.direction());
        // R4 landed first (single), R3 formed with it, R2 joined: one blockade at 12.
        Optional<Movable> occupant = board.occupantAt(new StandardPath((byte) 12));
        assertTrue(occupant.get() instanceof Blockade);
        assertEquals(3, ((Blockade) occupant.get()).size());
    }

    @Test
    public void forceBreakWithoutBlockadeReturnsNothing()
    {
        Player player = playerOf(List.of(piece(Colour.RED, (byte) 1, Direction.CLOCKWISE)));

        assertTrue(service.forceBreak(player, board).isEmpty());
    }
}
