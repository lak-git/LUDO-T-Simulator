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
import com.ludot.service.LudoBlockadeService;
import com.ludot.service.LudoMoveExecutor;
import com.ludot.service.LudoMoveValidator;
import com.ludot.service.LudoMysteryCellService;
import com.ludot.service.LudoTurnResolutionService;
import com.ludot.service.MysteryCellService;
import com.ludot.utils.random.Coin;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.GameEventListener;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;


/** Shared test doubles and engine factories for the GameEngine test suite. */
public final class GameEngineTestSupport
{
    private GameEngineTestSupport() { }

    static final class RecordingListener implements GameEventListener
    {
        final List<GameEvent> events = new ArrayList<>();

        @Override
        public void onEvent(GameEvent event)
        {
            events.add(event);
        }
    }

    static final class RecordingPublisher implements GameEventPublisher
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
    static final class FakeDice extends Dice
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
    static final class ScriptThenRandomDice extends Dice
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

    static List<Piece> pieces(Colour colour)
    {
        return List.of(
            new Piece(colour, (byte) 1),
            new Piece(colour, (byte) 2),
            new Piece(colour, (byte) 3),
            new Piece(colour, (byte) 4));
    }

    static Player[] players()
    {
        return new Player[] {
            new AIPlayer(Colour.RED, pieces(Colour.RED), new RedStrategy()),
            new AIPlayer(Colour.GREEN, pieces(Colour.GREEN), new GreenStrategy()),
            new AIPlayer(Colour.YELLOW, pieces(Colour.YELLOW), new YellowStrategy()),
            new AIPlayer(Colour.BLUE, pieces(Colour.BLUE), new BlueStrategy())};
    }

    /** Deterministic mystery-cell stream for the engine tests (separate RNG per spec). */
    static final long MYSTERY_SEED = 31337L;

    static LudoTurnResolutionService turnService()
    {
        LudoMoveValidator validator = new LudoMoveValidator();
        LudoMoveExecutor executor = new LudoMoveExecutor();
        MysteryCellService mysteryService = new LudoMysteryCellService(new DefaultRNG(MYSTERY_SEED));
        return new LudoTurnResolutionService(validator, executor,
            new LudoBlockadeService(validator, executor), mysteryService,
            new Coin(new DefaultRNG(7777L)));
    }

    static MysteryCellService mysteryService()
    {
        return new LudoMysteryCellService(new DefaultRNG(MYSTERY_SEED));
    }

    static GameEngine engine(FourPlayerBoard board, Player[] players, Dice dice,
                             RecordingPublisher publisher, RoundTracker tracker)
    {
        return new GameEngine(board, players, dice, turnService(), mysteryService(), publisher, tracker);
    }

    static GameEngine engineWithMysterySeed(FourPlayerBoard board, Player[] players, Dice dice,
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

    static boolean isRedMoveEvent(GameEvent event)
    {
        return (event instanceof PieceMovedToStartEvent moved && moved.colour() == Colour.RED)
            || (event instanceof PieceAdvancedEvent advanced && advanced.colour() == Colour.RED);
    }
}
