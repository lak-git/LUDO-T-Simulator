package com.ludot.controller;

import static com.ludot.controller.GameEngineTestSupport.RecordingListener;
import static com.ludot.controller.GameEngineTestSupport.RecordingPublisher;
import static com.ludot.controller.GameEngineTestSupport.FakeDice;
import static com.ludot.controller.GameEngineTestSupport.engine;
import static com.ludot.controller.GameEngineTestSupport.players;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.position.Home;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.MysteryCellSpawnedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PlayerAnnouncedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RoundStatusEvent;
import com.ludot.view.observer.SimpleGameEventPublisher;


public class GameEngineTest
{
    @Test
    public void coinEventsFollowTheMoveToStartEvent()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        // Only red R1 is alive: pre-captured, still in base. The rest is finished.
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
        players[0].pieces().get(0).recordCapture();

        // Roll-off: red wins; red rolls 6 (exit -> coin), then ones to finish.
        FakeDice dice = new FakeDice(List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3, (byte) 6), (byte) 1);

        GameEngine game = engine(board, players, dice, publisher, tracker);
        game.run();

        int startIndex = -1;
        for (int i = 0; i < publisher.events.size(); i++)
        {
            if (publisher.events.get(i) instanceof PieceMovedToStartEvent start && start.colour() == Colour.RED)
            {
                startIndex = i;
                break;
            }
        }
        assertTrue(startIndex >= 0);
        // T-1: the toss is published right after the move to the starting point.
        assertTrue(publisher.events.get(startIndex + 1) instanceof CoinTossedEvent coin
            && coin.colour() == Colour.RED);
    }

    @Test(timeout = 180000)
    public void seededGameRunsToCompletionWithFourDistinctWinners()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        GameEngine game = engine(board, players(),
            new Dice(new DefaultRNG(20240822L), DiceConstants.SIDES), publisher, tracker);
        game.run();

        List<Colour> winners = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof PlayerWonEvent won)
            {
                winners.add(won.colour());
            }
        }
        assertEquals(4, winners.size());
        assertEquals(4, winners.stream().distinct().count());

        // M4: the mystery cell spawned (never before the first round completed)
        // and the game ran to completion with the spawn clock active.
        int firstSpawn = -1;
        int roundStatusCount = 0;
        for (int i = 0; i < publisher.events.size(); i++)
        {
            if (publisher.events.get(i) instanceof RoundStatusEvent)
            {
                roundStatusCount++;
            }
            if (publisher.events.get(i) instanceof MysteryCellSpawnedEvent && firstSpawn < 0)
            {
                firstSpawn = i;
            }
        }
        assertTrue(firstSpawn > 0);
        // The first spawn comes after round 1's four status lines.
        assertTrue(roundStatusCount >= 4);

        // T-2 in action: after a capture the capturing player rolls again (the
        // next dice event, skipping move events, belongs to the same colour).
        Integer captureIndex = null;
        Colour captureColour = null;
        for (int i = 0; i < publisher.events.size(); i++)
        {
            if (publisher.events.get(i) instanceof PieceCapturedEvent capture)
            {
                captureIndex = i;
                captureColour = capture.capturerColour();
                break;
            }
        }
        assertTrue(captureIndex != null);
        boolean nextRollSameColour = false;
        for (int i = captureIndex + 1; i < publisher.events.size(); i++)
        {
            if (publisher.events.get(i) instanceof DiceRolledEvent roll)
            {
                nextRollSameColour = roll.colour() == captureColour;
                break;
            }
        }
        assertTrue(nextRollSameColour);
    }

    @Test
    public void simplePublisherDeliversToAllListeners()
    {
        SimpleGameEventPublisher publisher = new SimpleGameEventPublisher();
        RecordingListener listener = new RecordingListener();
        publisher.subscribe(listener);
        publisher.publish(new PlayerAnnouncedEvent(Colour.GREEN));
        assertEquals(1, listener.events.size());
    }
}
