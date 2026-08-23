package com.ludot.controller;

import java.util.ArrayList;
import java.util.List;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.strategy.BlueStrategy;
import com.ludot.model.player.strategy.GreenStrategy;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.player.strategy.YellowStrategy;
import com.ludot.model.position.Home;
import com.ludot.model.position.StandardPath;
import com.ludot.service.LudoMoveExecutor;
import com.ludot.service.LudoMoveValidator;
import com.ludot.service.LudoTurnResolutionService;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.GameEventListener;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundStatusEvent;
import com.ludot.view.observer.SimpleGameEventPublisher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;


public class GameEngineTest
{
    // ---------- test doubles ----------

    private static final class RecordingListener implements GameEventListener
    {
        final List<GameEvent> events = new ArrayList<>();

        @Override
        public void onEvent(GameEvent event)
        {
            events.add(event);
        }
    }

    private static final class RecordingPublisher implements GameEventPublisher
    {
        final List<GameEvent> events = new ArrayList<>();

        @Override
        public void subscribe(GameEventListener listener) { }

        @Override
        public void publish(GameEvent event)
        {
            events.add(event);
        }
    }

    /** Returns the scripted values in order, then repeats the tail value forever. */
    private static final class FakeDice extends Dice
    {
        private final List<Byte> sequence;
        private final byte tail;
        private int cursor;

        FakeDice(List<Byte> sequence, byte tail)
        {
            super(null, DiceConstants.SIDES);
            this.sequence = sequence;
            this.tail = tail;
        }

        @Override
        public byte roll()
        {
            return cursor < sequence.size() ? sequence.get(cursor++) : tail;
        }
    }

    // ---------- helpers ----------

    private static List<Piece> pieces(Colour colour)
    {
        return List.of(
            new Piece(colour, (byte) 1),
            new Piece(colour, (byte) 2),
            new Piece(colour, (byte) 3),
            new Piece(colour, (byte) 4));
    }

    private static List<Player> players()
    {
        return List.of(
            new AIPlayer(Colour.RED, pieces(Colour.RED), new RedStrategy()),
            new AIPlayer(Colour.GREEN, pieces(Colour.GREEN), new GreenStrategy()),
            new AIPlayer(Colour.YELLOW, pieces(Colour.YELLOW), new YellowStrategy()),
            new AIPlayer(Colour.BLUE, pieces(Colour.BLUE), new BlueStrategy()));
    }

    private static GameEngine engine(FourPlayerBoard board, List<Player> players, Dice dice,
                                     RecordingPublisher publisher, RoundTracker tracker)
    {
        return new GameEngine(board, players, dice,
            new LudoTurnResolutionService(new LudoMoveValidator(), new LudoMoveExecutor()),
            publisher, tracker);
    }

    private static boolean isRedMoveEvent(GameEvent event)
    {
        return (event instanceof PieceMovedToStartEvent moved && moved.colour() == Colour.RED)
            || (event instanceof PieceAdvancedEvent advanced && advanced.colour() == Colour.RED);
    }

    // ---------- tests ----------

    @Test
    public void rollOffTieIsReRolledAmongTiedPlayersOnlyAndWinnerStartsRotation()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        // Everyone finished: the game body is skipped, the roll-off alone is exercised.
        List<Player> players = players();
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

    @Test
    public void thirdConsecutiveSixForfeitsTurnWithoutExecutingAThirdMove()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        List<Player> players = players();
        // Green, yellow, blue finished; red has only R1 left, in base.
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

        // Roll-off: red 4 wins outright; red's turn then rolls 6 (exit), 6 (advance), 6 (forfeit).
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

        // The first two sixes each produced a move; the third was forfeited
        // (the event right after the third dice event is not a move).
        assertTrue(isRedMoveEvent(publisher.events.get(redDiceIndices.get(0) + 1)));
        assertTrue(isRedMoveEvent(publisher.events.get(redDiceIndices.get(1) + 1)));
        assertFalse(isRedMoveEvent(publisher.events.get(redDiceIndices.get(2) + 1)));

        assertTrue(tracker.roundNumber() > 0);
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
    }

    @Test
    public void simplePublisherDeliversToAllListeners()
    {
        SimpleGameEventPublisher publisher = new SimpleGameEventPublisher();
        RecordingListener listener = new RecordingListener();
        publisher.subscribe(listener);
        publisher.publish(new com.ludot.view.observer.PlayerAnnouncedEvent(Colour.GREEN));
        assertEquals(1, listener.events.size());
    }

    @Test
    public void runWithOneRemainingPlayerPublishesRoundStatusUntilTheWin()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        RecordingPublisher publisher = new RecordingPublisher();
        RoundTracker tracker = new RoundTracker();

        List<Player> players = players();
        // Green, yellow and blue finished; red has R2-R4 home and R1 one cell
        // before its approach (needs seven 1-rolls to reach Home).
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
        board.place(players.get(0).pieces().get(0), new StandardPath((byte) 19));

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
}
