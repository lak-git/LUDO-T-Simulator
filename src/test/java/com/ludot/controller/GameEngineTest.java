package com.ludot.controller;

import java.util.ArrayList;
import java.util.List;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.strategy.BlueStrategy;
import com.ludot.model.player.strategy.GreenStrategy;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.player.strategy.YellowStrategy;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.LudoBlockadeService;
import com.ludot.service.LudoMoveExecutor;
import com.ludot.service.LudoMoveValidator;
import com.ludot.service.LudoMysteryCellService;
import com.ludot.service.LudoTurnResolutionService;
import com.ludot.service.MysteryCellService;
import com.ludot.utils.random.Coin;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.GameEventListener;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.HomeGateOpenedEvent;
import com.ludot.view.observer.MysteryCellSpawnedEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceTeleportedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundStatusEvent;
import com.ludot.view.observer.SimpleGameEventPublisher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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

    /** Returns the scripted values in order, then rolls randomly forever. */
    private static final class ScriptThenRandomDice extends Dice
    {
        private final List<Byte> script;
        private final Dice fallback;
        private int cursor;

        ScriptThenRandomDice(List<Byte> script, long seed)
        {
            super(null, DiceConstants.SIDES);
            this.script = script;
            this.fallback = new Dice(new DefaultRNG(seed), DiceConstants.SIDES);
        }

        @Override
        public byte roll()
        {
            return cursor < script.size() ? script.get(cursor++) : fallback.roll();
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

    private static Player[] players()
    {
        return new Player[] {
            new AIPlayer(Colour.RED, pieces(Colour.RED), new RedStrategy()),
            new AIPlayer(Colour.GREEN, pieces(Colour.GREEN), new GreenStrategy()),
            new AIPlayer(Colour.YELLOW, pieces(Colour.YELLOW), new YellowStrategy()),
            new AIPlayer(Colour.BLUE, pieces(Colour.BLUE), new BlueStrategy())};
    }

    /** Deterministic mystery-cell stream for the engine tests (separate RNG per spec). */
    private static final long MYSTERY_SEED = 31337L;

    private static LudoTurnResolutionService turnService()
    {
        LudoMoveValidator validator = new LudoMoveValidator();
        LudoMoveExecutor executor = new LudoMoveExecutor();
        MysteryCellService mysteryService = new LudoMysteryCellService(new DefaultRNG(MYSTERY_SEED));
        return new LudoTurnResolutionService(validator, executor,
            new LudoBlockadeService(validator, executor), mysteryService,
            new Coin(new DefaultRNG(7777L)));
    }

    private static MysteryCellService mysteryService()
    {
        return new LudoMysteryCellService(new DefaultRNG(MYSTERY_SEED));
    }

    private static GameEngine engine(FourPlayerBoard board, Player[] players, Dice dice,
                                     RecordingPublisher publisher, RoundTracker tracker)
    {
        return new GameEngine(board, players, dice, turnService(), mysteryService(), publisher, tracker);
    }

    private static GameEngine engineWithMysterySeed(FourPlayerBoard board, Player[] players, Dice dice,
                                                    RecordingPublisher publisher, RoundTracker tracker,
                                                    long mysterySeed)
    {
        LudoMoveValidator validator = new LudoMoveValidator();
        LudoMoveExecutor executor = new LudoMoveExecutor();
        return new GameEngine(board, players, dice,
            new LudoTurnResolutionService(validator, executor,
                new LudoBlockadeService(validator, executor),
                new LudoMysteryCellService(new DefaultRNG(mysterySeed)),
                new Coin(new DefaultRNG(7777L))),
            new LudoMysteryCellService(new DefaultRNG(mysterySeed)),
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
        r1.changeDirection(Direction.CLOCKWISE);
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
            piece.changeDirection(Direction.CLOCKWISE);
            redBlockade.add(piece);
        }
        board.place(new Blockade(redBlockade), new StandardPath((byte) 10));

        for (int i = 0; i < 2; i++)
        {
            green.get(i).changeDirection(Direction.CLOCKWISE);
        }
        board.place(new Blockade(List.of(green.get(0), green.get(1))), new StandardPath((byte) 16));
        green.get(2).changeDirection(Direction.CLOCKWISE);
        green.get(2).recordCapture();
        board.place(green.get(2), new HomeStretch(Colour.GREEN, (byte) 3));
        green.get(3).changeDirection(Direction.CLOCKWISE);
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
        publisher.publish(new com.ludot.view.observer.PlayerAnnouncedEvent(Colour.GREEN));
        assertEquals(1, listener.events.size());
    }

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
        r1.changeDirection(Direction.CLOCKWISE);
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
        assertEquals(List.of(com.ludot.config.enums.Teleportation.BETA), teleport.targets());
        assertEquals(new StandardPath((byte) 19), teleport.finalPosition());
        assertTrue(teleport.statusApplied().get() instanceof com.ludot.model.effect.Briefing);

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
        r1.changeDirection(Direction.CLOCKWISE);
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
        assertEquals(List.of(com.ludot.config.enums.Teleportation.BASE), teleport.targets());
        assertTrue(teleport.triggeredReset());
        assertNull(teleport.finalPosition());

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
        r1.changeDirection(Direction.CLOCKWISE);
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
        r1.changeDirection(Direction.CLOCKWISE);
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
