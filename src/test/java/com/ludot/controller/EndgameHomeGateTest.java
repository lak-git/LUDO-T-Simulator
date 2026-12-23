package com.ludot.controller;

import static com.ludot.controller.GameEngineTestSupport.FakeDice;
import static com.ludot.controller.GameEngineTestSupport.RecordingPublisher;
import static com.ludot.controller.GameEngineTestSupport.engine;
import static com.ludot.controller.GameEngineTestSupport.players;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.position.Home;
import com.ludot.model.position.StandardPath;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.HomeGateOpenedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RoundStatusEvent;


public class EndgameHomeGateTest
{
    @Test
    public void runWithOneRemainingPlayerPublishesRoundStatusUntilTheWin()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        // Green, yellow and blue finished; red has R2-R4 home and R1 one cell
        // before its approach (pre-captured; needs seven 1-rolls to reach Home).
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

        // Roll-off: red 4 wins; every subsequent game roll is 1.
        FakeDice dice = new FakeDice(List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3), (byte) 1);

        GameEngine game = engine(board, players, dice, publisher, tracker);
        game.run();

        List<Colour> winners = new ArrayList<>();
        int roundStatusEvents = 0;
        for (GameEvent event : publisher.events)
        {
            if (event instanceof PlayerWonEvent won) winners.add(won.colour());
            if (event instanceof RoundStatusEvent) roundStatusEvents++;
        }
        assertTrue(winners.contains(Colour.RED));
        // Red needs seven rolls: status published after rounds 1-6, win in round 7.
        assertEquals(6, roundStatusEvents);
        assertEquals(7, tracker.roundNumber());
    }

    @Test(timeout = 60000)
    public void uncapturedLastPieceWinsAfterTheHomeGateOpensAtTheBufferThreshold()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        // Only red R1 is alive and UNCAPTURED; everyone else is Home. The gate
        // therefore opens on red's third consecutive turn (HOME_GATE_BUFFER = 3).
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
        board.place(r1, new StandardPath((byte) 18));

        // Roll-off: red 4 wins; every subsequent game roll is 2. Without the
        // gate the piece would circle the ring forever; with it the game ends.
        FakeDice dice = new FakeDice(List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3), (byte) 2);

        GameEngine game = engine(board, players, dice, publisher, tracker);
        game.run();

        List<HomeGateOpenedEvent> gateEvents = new ArrayList<>();
        List<Colour> winners = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof HomeGateOpenedEvent gate) gateEvents.add(gate);
            if (event instanceof PlayerWonEvent won) winners.add(won.colour());
        }
        // The gate opens exactly once, at the buffer threshold, for red only.
        assertEquals(1, gateEvents.size());
        assertEquals(Colour.RED, gateEvents.get(0).colour());
        assertTrue(winners.contains(Colour.RED));
    }
}
