package com.ludot.controller;

import static com.ludot.controller.GameEngineTestSupport.FakeDice;
import static com.ludot.controller.GameEngineTestSupport.RecordingPublisher;
import static com.ludot.controller.GameEngineTestSupport.engine;
import static com.ludot.controller.GameEngineTestSupport.players;
import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.position.Home;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;


public class RollOffTest
{
    @Test
    public void rollOffTieIsReRolledAmongTiedPlayersOnlyAndWinnerStartsRotation()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        // Everyone finished: the game body is skipped, the roll-off alone is exercised.
        Player[] players = players();
        for (Player player : players)
        {
            for (Piece piece : player.pieces())
            {
                board.place(piece, new Home());
            }
        }

        // Roll-off: all four tie on 6; re-roll among all four: red 5, others 1.
        FakeDice dice = new FakeDice(List.of((byte) 6, (byte) 6, (byte) 6, (byte) 6,
            (byte) 5, (byte) 1, (byte) 1, (byte) 1), (byte) 1);

        GameEngine game = engine(board, players, dice, publisher, tracker);
        game.run();

        assertEquals(List.of(Colour.RED, Colour.GREEN, Colour.YELLOW, Colour.BLUE), tracker.rotationOrder());

        List<RollOffRollEvent> rollEvents = new ArrayList<>();
        List<RollOffResultEvent> resultEvents = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof RollOffRollEvent roll) rollEvents.add(roll);
            else if (event instanceof RollOffResultEvent result) resultEvents.add(result);
        }

        assertEquals(2, rollEvents.size());
        assertEquals(List.of(Colour.RED, Colour.GREEN, Colour.YELLOW, Colour.BLUE), rollEvents.get(0).order());
        assertEquals(List.of((byte) 6, (byte) 6, (byte) 6, (byte) 6), rollEvents.get(0).values());
        // Re-roll: same order, only the tied players.
        assertEquals(List.of(Colour.RED, Colour.GREEN, Colour.YELLOW, Colour.BLUE), rollEvents.get(1).order());
        assertEquals(1, resultEvents.size());
        assertEquals(Colour.RED, resultEvents.get(0).winner());
        assertEquals(List.of(Colour.RED, Colour.GREEN, Colour.YELLOW, Colour.BLUE),
            resultEvents.get(0).rotationOrder());
    }
}
