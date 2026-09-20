package com.ludot.controller;

import static com.ludot.controller.GameEngineTestSupport.FakeDice;
import static com.ludot.controller.GameEngineTestSupport.RecordingPublisher;
import static com.ludot.controller.GameEngineTestSupport.engineWithMysterySeed;
import static com.ludot.controller.GameEngineTestSupport.players;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.position.Home;
import com.ludot.model.position.StandardPath;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.MysteryCellSpawnedEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceTeleportedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RoundStatusEvent;


public class MysteryCellTeleportTest
{
    @Test(timeout = 60000)
    public void mysteryCellSpawnsOnlyAfterTwoRoundsAndATeleportIsPublished()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        // Everyone finished except red R1 (pre-captured, at 10, clockwise).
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
        board.place(r1, new StandardPath((byte) 10));

        // Roll-off: red 4 wins; every game roll is 1. Mystery seed 9 spawns the
        // cell at 13 (end of round 2); red lands on it in round 3 and teleports
        // to BETA (first target draw 1) -> briefing at 19, then finishes.
        FakeDice dice = new FakeDice(List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3), (byte) 1);

        GameEngine game = engineWithMysterySeed(board, players, dice, publisher, tracker, 9L);
        game.run();

        List<MysteryCellSpawnedEvent> spawns = new ArrayList<>();
        List<RoundStatusEvent> statuses = new ArrayList<>();
        List<PieceTeleportedEvent> teleports = new ArrayList<>();
        List<Colour> winners = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof MysteryCellSpawnedEvent spawn) spawns.add(spawn);
            else if (event instanceof RoundStatusEvent status) statuses.add(status);
            else if (event instanceof PieceTeleportedEvent teleport) teleports.add(teleport);
            else if (event instanceof PlayerWonEvent won) winners.add(won.colour());
        }

        // The first spawn appears only after the first round completed (the
        // spawn clock starts at the round-1 boundary, so the earliest possible
        // spawn is the round-2 boundary).
        assertFalse(spawns.isEmpty());
        int firstSpawnIndex = publisher.events.indexOf(spawns.get(0));
        assertTrue(firstSpawnIndex > publisher.events.indexOf(statuses.get(0)));
        assertEquals(new StandardPath((byte) 13), spawns.get(0).location());

        // The mystery landing in round 3 teleported R1 to Beta with a briefing.
        assertEquals(1, teleports.size());
        PieceTeleportedEvent teleport = teleports.get(0);
        assertEquals(Colour.RED, teleport.colour());
        assertEquals(List.of(Teleportation.BETA), teleport.teleport().targets());
        assertEquals(new StandardPath((byte) 19), teleport.teleport().finalPosition().get());
        assertTrue(teleport.teleport().statusApplied().get() instanceof com.ludot.model.effect.Briefing);

        // The game still terminates with red winning.
        assertEquals(List.of(Colour.RED), winners);
    }

    @Test(timeout = 60000)
    public void baseTeleportReportsTheMoveDirectionFromBeforeTheReset()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        Player[] players = players();
        // Everyone finished except red R1 (pre-captured, at 10, clockwise).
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
        board.place(r1, new StandardPath((byte) 10));

        // Roll-off: red 4 wins. Then: 1, 1, 1 (round 3 lands on the mystery cell
        // at 13 and teleports to BASE — a full reset), 6 (re-exit to X), then
        // ones to the finish. Mystery seed 240: first spawn at 13, first target
        // BASE. A later teleport on the way home only delays the win.
        FakeDice dice = new FakeDice(List.of((byte) 4, (byte) 1, (byte) 2, (byte) 3,
            (byte) 1, (byte) 1, (byte) 1, (byte) 6), (byte) 1);

        GameEngine game = engineWithMysterySeed(board, players, dice, publisher, tracker, 240L);
        game.run();

        List<PieceTeleportedEvent> teleports = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof PieceTeleportedEvent teleport) teleports.add(teleport);
        }
        // The first teleport (round 3) is the BASE reset; a later teleport may
        // happen on red's way home (here: BETA in round 22) — irrelevant here.
        assertFalse(teleports.isEmpty());
        PieceTeleportedEvent teleport = teleports.get(0);
        assertEquals(List.of(Teleportation.BASE), teleport.teleport().targets());
        assertTrue(teleport.teleport().triggeredReset());
        assertNull(teleport.teleport().finalPosition().orElse(null));

        // The movement event for the mystery-landing move still reports the
        // direction the move used (the reset cleared the stored direction).
        int teleportIndex = publisher.events.indexOf(teleport);
        assertTrue(publisher.events.get(teleportIndex - 1) instanceof PieceAdvancedEvent advanced
            && advanced.piece() == r1 && advanced.direction() == Direction.CLOCKWISE);

        // Red re-exited from base and the game still terminates with a win.
        boolean reExited = false;
        List<Colour> winners = new ArrayList<>();
        for (GameEvent event : publisher.events)
        {
            if (event instanceof PieceMovedToStartEvent start && start.piece() == r1) reExited = true;
            if (event instanceof PlayerWonEvent won) winners.add(won.colour());
        }
        assertTrue(reExited);
        assertEquals(List.of(Colour.RED), winners);
    }
}
