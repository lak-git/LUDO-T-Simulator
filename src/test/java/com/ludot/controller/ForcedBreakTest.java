package com.ludot.controller;

import static com.ludot.controller.GameEngineTestSupport.FakeDice;
import static com.ludot.controller.GameEngineTestSupport.RecordingPublisher;
import static com.ludot.controller.GameEngineTestSupport.ScriptThenRandomDice;
import static com.ludot.controller.GameEngineTestSupport.engine;
import static com.ludot.controller.GameEngineTestSupport.isRedMoveEvent;
import static com.ludot.controller.GameEngineTestSupport.players;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.PieceAdvancedEvent;


public class ForcedBreakTest
{
    @Test
    public void thirdConsecutiveSixWithoutBlockadeForfeitsTheTurn()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        // Green, yellow, blue finished; red has only R1 left, one cell before its
        // approach (pre-captured so it can finish after the forfeit).
        for (Player player : players)
        {
            for (Piece piece : player.pieces())
            {
                if (player.colour() != Colour.RED || piece.index != 1)
                {
                    board.place(piece, new Home());
                }
            }
        }
        Piece r1 = players[0].pieces().get(0);
        r1.setDirection(Direction.CLOCKWISE);
        r1.recordCapture();
        board.place(r1, new StandardPath((byte) 19));

        // Roll-off: red 4 wins outright; red then rolls 6 (advance into stretch), 6 (no move), 6 (forfeit).
        FakeDice dice = new FakeDice(List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3,
            (byte) 6, (byte) 6, (byte) 6), (byte) 1);

        GameEngine game = engine(board, players, dice, publisher, tracker);
        game.run();

        List<Integer> redDiceIndices = new ArrayList<>();
        for (int i = 0; i < publisher.events.size(); i++)
        {
            GameEvent event = publisher.events.get(i);
            if (event instanceof DiceRolledEvent roll && roll.colour() == Colour.RED)
            {
                redDiceIndices.add(i);
            }
        }

        // Red's first three rolls are the scripted 6, 6, 6.
        assertEquals(6, ((DiceRolledEvent) publisher.events.get(redDiceIndices.get(0))).value());
        assertEquals(6, ((DiceRolledEvent) publisher.events.get(redDiceIndices.get(1))).value());
        assertEquals(6, ((DiceRolledEvent) publisher.events.get(redDiceIndices.get(2))).value());

        // The first six produced a move; the second is blocked; the third was
        // forfeited (no move event right after it), and no blockade was broken.
        assertTrue(isRedMoveEvent(publisher.events.get(redDiceIndices.get(0) + 1)));
        assertFalse(isRedMoveEvent(publisher.events.get(redDiceIndices.get(1) + 1)));
        assertFalse(isRedMoveEvent(publisher.events.get(redDiceIndices.get(2) + 1)));

        boolean anyBroken = false;
        for (GameEvent event : publisher.events)
        {
            if (event instanceof BlockadeBrokenEvent)
            {
                anyBroken = true;
            }
        }
        assertFalse(anyBroken);
        assertTrue(tracker.roundNumber() > 0);
    }

    @Test(timeout = 300000)
    public void thirdConsecutiveSixWithBlockadeForcesTheBreak()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        List<Piece> red = players[0].pieces();
        List<Piece> green = players[1].pieces();

        // Red: one 4-piece blockade at 10 (all clockwise). Green: a 2-piece
        // blockade at 16 (which blocks any single 6-move from 10, so the red
        // blockade survives the first two sixes) plus two stretch pieces with
        // captures pre-done. Yellow and blue are finished.
        List<Piece> redBlockade = new ArrayList<>();
        for (Piece piece : red)
        {
            piece.setDirection(Direction.CLOCKWISE);
            redBlockade.add(piece);
        }
        board.place(new Blockade(redBlockade), new StandardPath((byte) 10));

        for (int i = 0; i < 2; i++)
        {
            green.get(i).setDirection(Direction.CLOCKWISE);
        }
        board.place(new Blockade(List.of(green.get(0), green.get(1))), new StandardPath((byte) 16));
        green.get(2).setDirection(Direction.CLOCKWISE);
        green.get(2).recordCapture();
        board.place(green.get(2), new HomeStretch(Colour.GREEN, (byte) 3));
        green.get(3).setDirection(Direction.CLOCKWISE);
        green.get(3).recordCapture();
        board.place(green.get(3), new HomeStretch(Colour.GREEN, (byte) 4));

        for (Player player : players)
        {
            if (player.colour() != Colour.RED && player.colour() != Colour.GREEN)
            {
                for (Piece piece : player.pieces())
                {
                    board.place(piece, new Home());
                }
            }
        }

        // Roll-off: red wins outright; red's turn: 6, 6, 6 (the third forces the
        // break), then random rolls for the rest of the game.
        ScriptThenRandomDice dice = new ScriptThenRandomDice(
            List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3, (byte) 6, (byte) 6, (byte) 6), 20240822L);

        GameEngine game = engine(board, players, dice, publisher, tracker);
        game.run();

        List<BlockadeBrokenEvent> brokenEvents = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof BlockadeBrokenEvent broken)
            {
                brokenEvents.add(broken);
            }
        }
        assertEquals(1, brokenEvents.size());
        BlockadeBrokenEvent broken = brokenEvents.get(0);
        assertTrue(broken.byForce());
        assertEquals(Colour.RED, broken.colour());
        assertEquals(3, broken.leavers().size());
        assertEquals((byte) 4, broken.leavers().get(0).index);
        assertEquals((byte) 3, broken.leavers().get(1).index);
        assertEquals((byte) 2, broken.leavers().get(2).index);
        assertEquals((byte) 2, broken.unitsEach());
        assertEquals((byte) 1, broken.stayer().index);

        // A leaver movement event was published for the last-joined leaver.
        boolean leaverAdvanced = false;
        for (GameEvent event : publisher.events)
        {
            if (event instanceof PieceAdvancedEvent advanced && advanced.colour() == Colour.RED
                && advanced.piece().index == 4)
            {
                leaverAdvanced = true;
            }
        }
        assertTrue(leaverAdvanced);
    }
}
