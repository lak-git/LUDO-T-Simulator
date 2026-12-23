package com.ludot.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.Board;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.service.result.ValidationResult;
import com.ludot.utils.random.Coin;


/** Shared fakes and helpers for the LudoTurnResolutionService test suite. */
final class TurnResolutionTestSupport
{
    private TurnResolutionTestSupport() { }

    static final class FakePlayer implements Player
    {
        private final Colour colour;
        private final PlayerAction action;
        private final List<Piece> pieces;

        FakePlayer(PlayerAction action)
        {
            this(Colour.RED, action, List.of());
        }

        FakePlayer(PlayerAction action, List<Piece> pieces)
        {
            this(Colour.RED, action, pieces);
        }

        FakePlayer(Colour colour, PlayerAction action, List<Piece> pieces)
        {
            this.colour = colour;
            this.action = action;
            this.pieces = pieces;
        }

        @Override
        public Colour colour() { return colour; }

        @Override
        public List<Piece> pieces() { return pieces; }

        @Override
        public PlayerAction decide(TurnContext context) { return action; }
    }

    static final class FakeValidator implements MoveValidator
    {
        final ValidationResult result;
        final List<Boolean> gateHistory = new ArrayList<>();
        PlayerAction lastAction;
        byte lastRoll;
        boolean lastHomeGateOpen;

        FakeValidator(ValidationResult result)
        {
            this.result = result;
        }

        @Override
        public ValidationResult validateMove(PlayerAction action, ROBoard board, byte roll,
                                             boolean homeGateOpen)
        {
            this.lastAction = action;
            this.lastRoll = roll;
            this.lastHomeGateOpen = homeGateOpen;
            this.gateHistory.add(homeGateOpen);
            return result;
        }
    }

    static final class FakeExecutor implements MoveExecutor
    {
        final MoveOutcome outcome;
        PlayerAction lastAction;
        ValidationResult lastValidation;

        FakeExecutor(MoveOutcome outcome)
        {
            this.outcome = outcome;
        }

        @Override
        public MoveOutcome execute(PlayerAction action, ValidationResult validation, Board board)
        {
            this.lastAction = action;
            this.lastValidation = validation;
            return outcome;
        }
    }

    static final class FakeBlockadeService implements BlockadeService
    {
        final MoveOutcome outcome;
        Blockade lastBlockade;
        byte lastRoll;

        FakeBlockadeService(MoveOutcome outcome)
        {
            this.outcome = outcome;
        }

        @Override
        public Optional<Blockade> blockadeAt(BoardPosition position, ROBoard board)
        {
            return Optional.empty();
        }

        @Override
        public MoveOutcome moveBlockade(Blockade blockade, byte roll, Board board, boolean homeGateOpen)
        {
            this.lastBlockade = blockade;
            this.lastRoll = roll;
            return outcome;
        }

        @Override
        public List<MoveOutcome> forceBreak(Player player, Board board)
        {
            return List.of();
        }
    }

    static final class FakeMysteryCellService implements MysteryCellService
    {
        @Override
        public void advanceClock(Board board)
        {
        }

        @Override
        public Optional<com.ludot.model.board.cell.MysteryCell> spawnedThisRound()
        {
            return Optional.empty();
        }

        @Override
        public TeleportOutcome resolveLanding(Piece piece, Board board)
        {
            return new TeleportOutcome(List.of(), Optional.empty(),
                Optional.empty(), false, false, Optional.empty());
        }
    }

    static final class FakeCoin extends Coin
    {
        private final CoinSide side;

        FakeCoin(CoinSide side)
        {
            super(null);
            this.side = side;
        }

        @Override
        public CoinSide toss()
        {
            return side;
        }
    }

    static final MysteryCellService MYSTERY = new FakeMysteryCellService();

    static ValidationResult legal()
    {
        return ValidationResult.noLegalMove();
    }

    static List<Piece> piecesOf(Colour colour)
    {
        return List.of(
            new Piece(colour, (byte) 1),
            new Piece(colour, (byte) 2),
            new Piece(colour, (byte) 3),
            new Piece(colour, (byte) 4));
    }

    /** All pieces of green, yellow and blue at Home; returns the full roster. */
    static Player[] endgameRoster(FourPlayerBoard board, FakePlayer red)
    {
        FakePlayer green = new FakePlayer(Colour.GREEN, new NoLegalMove(), piecesOf(Colour.GREEN));
        FakePlayer yellow = new FakePlayer(Colour.YELLOW, new NoLegalMove(), piecesOf(Colour.YELLOW));
        FakePlayer blue = new FakePlayer(Colour.BLUE, new NoLegalMove(), piecesOf(Colour.BLUE));
        for (Player other : new Player[] { green, yellow, blue })
        {
            for (Piece piece : other.pieces())
            {
                board.place(piece, new Home());
            }
        }
        return new Player[] { red, green, yellow, blue };
    }

    static LudoTurnResolutionService serviceWith(FakeValidator validator)
    {
        return new LudoTurnResolutionService(validator, new FakeExecutor(null),
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));
    }

    /** Real-services helper: real validator, executor, blockade and mystery services. */
    static LudoTurnResolutionService realService(MysteryCellService mystery)
    {
        return new LudoTurnResolutionService(new LudoMoveValidator(), new LudoMoveExecutor(),
            new LudoBlockadeService(new LudoMoveValidator(), new LudoMoveExecutor()), mystery,
            new FakeCoin(CoinSide.HEADS));
    }
}
