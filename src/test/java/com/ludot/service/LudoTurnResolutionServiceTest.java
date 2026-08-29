package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.Test;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.Home;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.service.result.ValidationResult;
import com.ludot.utils.random.Coin;


public class LudoTurnResolutionServiceTest
{
    private static final class FakePlayer implements Player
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

    private static final class FakeValidator implements MoveValidator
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
        public ValidationResult validateMove(PlayerAction action, com.ludot.model.board.ROBoard board, byte roll,
                                             boolean homeGateOpen)
        {
            this.lastAction = action;
            this.lastRoll = roll;
            this.lastHomeGateOpen = homeGateOpen;
            this.gateHistory.add(homeGateOpen);
            return result;
        }
    }

    private static final class FakeExecutor implements MoveExecutor
    {
        final MoveOutcome outcome;
        PlayerAction lastAction;
        ValidationResult lastValidation;

        FakeExecutor(MoveOutcome outcome)
        {
            this.outcome = outcome;
        }

        @Override
        public MoveOutcome execute(PlayerAction action, ValidationResult validation, com.ludot.model.board.Board board)
        {
            this.lastAction = action;
            this.lastValidation = validation;
            return outcome;
        }
    }

    private static final class FakeBlockadeService implements BlockadeService
    {
        final MoveOutcome outcome;
        Blockade lastBlockade;
        byte lastRoll;

        FakeBlockadeService(MoveOutcome outcome)
        {
            this.outcome = outcome;
        }

        @Override
        public Optional<Blockade> blockadeAt(com.ludot.model.position.BoardPosition position,
                                             com.ludot.model.board.ROBoard board)
        {
            return Optional.empty();
        }

        @Override
        public MoveOutcome moveBlockade(Blockade blockade, byte roll, com.ludot.model.board.Board board,
                                        Colour colour, boolean homeGateOpen)
        {
            this.lastBlockade = blockade;
            this.lastRoll = roll;
            return outcome;
        }

        @Override
        public List<MoveOutcome> forceBreak(Player player, com.ludot.model.board.Board board)
        {
            return List.of();
        }
    }

    private static final class FakeMysteryCellService implements MysteryCellService
    {
        @Override
        public Optional<com.ludot.model.board.cell.MysteryCell> onRoundElapsed(
            com.ludot.model.board.Board board)
        {
            return Optional.empty();
        }

        @Override
        public com.ludot.service.result.TeleportOutcome resolveLanding(Piece piece,
                                                                       com.ludot.model.board.Board board)
        {
            return new com.ludot.service.result.TeleportOutcome(List.of(), Optional.empty(),
                Optional.empty(), false, false, Optional.empty());
        }
    }

    private static final MysteryCellService MYSTERY = new FakeMysteryCellService();

    private static final class FakeCoin extends Coin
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

    private final FourPlayerBoard board = new FourPlayerBoard();

    private static ValidationResult legal()
    {
        return new ValidationResult(true, Optional.empty(), Optional.empty());
    }

    @Test
    public void happyPathFillsAllOutcomeFields()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.changeDirection(Direction.CLOCKWISE);
        AdvancePiece action = new AdvancePiece(piece, (byte) 3);
        ValidationResult validation = legal();
        MoveOutcome move = new MoveOutcome(new StandardPath((byte) 10), new StandardPath((byte) 13),
            Optional.empty(), Optional.empty());

        FakeValidator validator = new FakeValidator(validation);
        FakeExecutor executor = new FakeExecutor(move);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Player player = new FakePlayer(action);
        TurnOutcome outcome = service.resolveTurn(player, (byte) 3, board, new Player[] { player });

        assertSame(action, outcome.action());
        assertSame(validation, outcome.validation());
        assertSame(move, outcome.move());
        assertFalse(outcome.bonusRoll());
        assertFalse(outcome.rollIgnored());
        assertNull(outcome.coinSide());
        assertSame(action, validator.lastAction);
        assertEquals((byte) 3, validator.lastRoll);
        assertSame(action, executor.lastAction);
        assertSame(validation, executor.lastValidation);
    }

    @Test
    public void noLegalMoveIgnoresRollWithoutCallingExecutor()
    {
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(null);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Player player = new FakePlayer(new NoLegalMove());
        TurnOutcome outcome = service.resolveTurn(player, (byte) 2, board, new Player[] { player });

        assertTrue(outcome.rollIgnored());
        assertNull(outcome.move());
        assertTrue(outcome.validation().isLegal());
        assertFalse(outcome.bonusRoll());
        assertNull(executor.lastAction);
    }

    @Test
    public void illegalValidationIgnoresRollWithoutCallingExecutor()
    {
        Piece blocker = new Piece(Colour.RED, (byte) 2);
        ValidationResult illegal = new ValidationResult(false, Optional.of(blocker), Optional.empty());
        FakeValidator validator = new FakeValidator(illegal);
        FakeExecutor executor = new FakeExecutor(null);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Piece piece = new Piece(Colour.RED, (byte) 1);
        Player player = new FakePlayer(new AdvancePiece(piece, (byte) 3));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 3, board, new Player[] { player });

        assertTrue(outcome.rollIgnored());
        assertNull(outcome.move());
        assertFalse(outcome.validation().isLegal());
        assertNull(executor.lastAction);
    }

    @Test
    public void rollOfSixGrantsBonusRoll()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(
            new MoveOutcome(null, new StandardPath((byte) 26), Optional.empty(), Optional.empty()));
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Player player = new FakePlayer(new MoveFrombase(piece));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 6, board, new Player[] { player });

        assertTrue(outcome.bonusRoll());
        assertFalse(outcome.rollIgnored());
    }

    @Test
    public void moveFrombaseTossesHeadsAndSetsClockwiseBeforeExecute()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        MoveFrombase action = new MoveFrombase(piece);
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(
            new MoveOutcome(null, new StandardPath((byte) 26), Optional.empty(), Optional.empty()));
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Player player = new FakePlayer(action);
        TurnOutcome outcome = service.resolveTurn(player, (byte) 6, board, new Player[] { player });

        assertSame(CoinSide.HEADS, outcome.coinSide());
        assertEquals(Direction.CLOCKWISE, piece.direction());
        assertSame(action, executor.lastAction);
    }

    @Test
    public void moveFrombaseTossesTailsAndSetsCounterclockwise()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(
            new MoveOutcome(null, new StandardPath((byte) 26), Optional.empty(), Optional.empty()));
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.TAILS));

        Player player = new FakePlayer(new MoveFrombase(piece));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 6, board, new Player[] { player });

        assertSame(CoinSide.TAILS, outcome.coinSide());
        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());
    }

    @Test
    public void captureGrantsBonusRoll()
    {
        Piece victim = new Piece(Colour.GREEN, (byte) 1);
        MoveOutcome capture = new MoveOutcome(new StandardPath((byte) 10), new StandardPath((byte) 13),
            Optional.of(victim), Optional.empty());
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(capture);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Piece piece = new Piece(Colour.RED, (byte) 1);
        Player player = new FakePlayer(new AdvancePiece(piece, (byte) 3));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 3, board, new Player[] { player });

        // T-2: the capture grants a bonus roll even on a non-six.
        assertTrue(outcome.bonusRoll());
        assertFalse(outcome.rollIgnored());
    }

    @Test
    public void blockadeCapturingAnOpponentBlockadeGrantsBonusRoll()
    {
        Blockade captured = new Blockade(List.of(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        MoveOutcome capture = new MoveOutcome(new StandardPath((byte) 10), new StandardPath((byte) 8),
            Optional.empty(), Optional.empty(), Optional.of(captured));
        Blockade blockade = new Blockade(List.of(new Piece(Colour.RED, (byte) 1), new Piece(Colour.RED, (byte) 2)));
        FakeValidator validator = new FakeValidator(legal());
        FakeBlockadeService blockadeService = new FakeBlockadeService(capture);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator,
            new FakeExecutor(null), blockadeService, MYSTERY, new FakeCoin(CoinSide.HEADS));

        Player player = new FakePlayer(new MoveBlockade(blockade, (byte) 4));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 4, board, new Player[] { player });

        assertTrue(outcome.bonusRoll());
        assertSame(blockade, blockadeService.lastBlockade);
        assertEquals((byte) 4, blockadeService.lastRoll);
        assertSame(captured, outcome.capturedBlockade().get());
        assertSame(blockade, outcome.movedBlockade().get());
    }

    // ------------------------------------------------- T-7 home-gate buffer

    private static List<Piece> piecesOf(Colour colour)
    {
        return List.of(
            new Piece(colour, (byte) 1),
            new Piece(colour, (byte) 2),
            new Piece(colour, (byte) 3),
            new Piece(colour, (byte) 4));
    }

    /** All pieces of green, yellow and blue at Home; returns the full roster. */
    private Player[] endgameRoster(FakePlayer red)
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

    private LudoTurnResolutionService serviceWith(FakeValidator validator)
    {
        return new LudoTurnResolutionService(validator, new FakeExecutor(null),
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));
    }

    @Test
    public void homeGateBufferCountsConsecutiveTurnsAndOpensAtTheThreshold()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.changeDirection(Direction.CLOCKWISE);
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 2), List.of(r1));
        Player[] players = endgameRoster(red);

        FakeValidator validator = new FakeValidator(legal());
        LudoTurnResolutionService service = serviceWith(validator);

        TurnOutcome first = service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome second = service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome third = service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome fourth = service.resolveTurn(red, (byte) 2, board, players);

        // homeGateOpened is true ONLY on the turn the buffer crosses the threshold.
        assertFalse(first.homeGateOpened());
        assertFalse(second.homeGateOpened());
        assertTrue(third.homeGateOpened());
        assertFalse(fourth.homeGateOpened());
        // The validator receives the gate closed on turns 1-2, open from turn 3 on.
        assertEquals(List.of(false, false, true, true), validator.gateHistory);
    }

    @Test
    public void homeGateBufferResetsWhenAnOpponentPieceIsOnTheBoard()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.changeDirection(Direction.CLOCKWISE);
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 2), List.of(r1));
        Player[] players = endgameRoster(red);

        FakeValidator validator = new FakeValidator(legal());
        LudoTurnResolutionService service = serviceWith(validator);

        // Turn 1: all others home -> buffer 1, gate still closed.
        assertFalse(service.resolveTurn(red, (byte) 2, board, players).homeGateOpened());

        // A blue piece leaves Home for the ring: the condition fails from now on.
        board.clear(new Home());
        Piece blueLeaver = players[3].pieces().get(3);
        blueLeaver.changeDirection(Direction.CLOCKWISE);
        board.place(blueLeaver, new StandardPath((byte) 5));

        for (int turn = 0; turn < 4; turn++)
        {
            assertFalse(service.resolveTurn(red, (byte) 2, board, players).homeGateOpened());
        }
        // The buffer keeps resetting to 0: the validator saw the gate closed
        // on every one of the five turns.
        assertEquals(List.of(false, false, false, false, false), validator.gateHistory);
    }

    @Test
    public void homeGateBufferIsTrackedPerPlayer()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        board.place(r1, new Home());
        FakePlayer red = new FakePlayer(Colour.RED, new NoLegalMove(), List.of(r1));
        Player[] players = endgameRoster(red);
        FakePlayer green = (FakePlayer) players[1];

        LudoTurnResolutionService service = serviceWith(new FakeValidator(legal()));

        service.resolveTurn(red, (byte) 2, board, players);
        service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome redThird = service.resolveTurn(red, (byte) 2, board, players);
        // Green's buffer is separate: its first qualifying turn is only number 1.
        TurnOutcome greenFirst = service.resolveTurn(green, (byte) 2, board, players);

        assertTrue(redThird.homeGateOpened());
        assertFalse(greenFirst.homeGateOpened());
    }

    @Test
    public void resolveForcedBreakWithBlockadeFillsBreakFields()
    {
        Piece first = new Piece(Colour.RED, (byte) 1);
        Piece second = new Piece(Colour.RED, (byte) 2);
        first.changeDirection(Direction.CLOCKWISE);
        second.changeDirection(Direction.CLOCKWISE);
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(blockade, new StandardPath((byte) 10));

        LudoTurnResolutionService service = new LudoTurnResolutionService(
            new LudoMoveValidator(), new LudoMoveExecutor(),
            new LudoBlockadeService(new LudoMoveValidator(), new LudoMoveExecutor()),
            MYSTERY, new FakeCoin(CoinSide.HEADS));

        TurnOutcome outcome = service.resolveForcedBreak(new FakePlayer(new NoLegalMove(), List.of(first, second)),
            board);

        assertTrue(outcome.forcedBreakApplied());
        assertSame(blockade, outcome.brokenBlockade());
        assertEquals((byte) 6, outcome.breakUnitsEach());
        assertEquals(1, outcome.breakMoves().size());
        assertSame(second, outcome.breakMoves().get(0).piece());
        assertFalse(outcome.bonusRoll());
    }

    @Test
    public void resolveForcedBreakWithoutBlockadeLeavesFlagFalse()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        LudoTurnResolutionService service = new LudoTurnResolutionService(
            new LudoMoveValidator(), new LudoMoveExecutor(),
            new LudoBlockadeService(new LudoMoveValidator(), new LudoMoveExecutor()),
            MYSTERY, new FakeCoin(CoinSide.HEADS));

        TurnOutcome outcome = service.resolveForcedBreak(new FakePlayer(new NoLegalMove(), List.of(piece)),
            board);

        assertFalse(outcome.forcedBreakApplied());
        assertTrue(outcome.breakMoves().isEmpty());
    }

    // ----------------------------------------------------- M4: briefing (T-13)

    /** Real-services helper: real validator, executor, blockade and mystery services. */
    private static LudoTurnResolutionService realService(com.ludot.service.MysteryCellService mystery)
    {
        return new LudoTurnResolutionService(new LudoMoveValidator(), new LudoMoveExecutor(),
            new LudoBlockadeService(new LudoMoveValidator(), new LudoMoveExecutor()), mystery,
            new FakeCoin(CoinSide.HEADS));
    }

    @Test
    public void briefingTripleThreeReleasesThePieceToBase()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.changeDirection(Direction.CLOCKWISE);
        r1.applyEffect(new com.ludot.model.effect.Briefing());
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new NoLegalMove(), List.of(r1));
        LudoTurnResolutionService service = serviceWith(new FakeValidator(legal()));

        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        assertTrue(service.resolveTurn(red, (byte) 3, board, new Player[] { red })
            .briefingReleased().contains(r1));

        // The piece is fully reset and off the board.
        assertTrue(board.positionOf(r1).isEmpty());
        assertTrue(r1.state() instanceof com.ludot.model.effect.Normal);
        assertNull(r1.direction());
    }

    @Test
    public void nonThreeRollResetsTheBriefingCounter()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.changeDirection(Direction.CLOCKWISE);
        r1.applyEffect(new com.ludot.model.effect.Briefing());
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new NoLegalMove(), List.of(r1));
        LudoTurnResolutionService service = serviceWith(new FakeValidator(legal()));

        // 3, 3, then a 4 resets the counter; the last roll of the four-turn
        // window (3) can only reach a count of 2: never released early. The
        // briefing then expires normally.
        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        assertTrue(service.resolveTurn(red, (byte) 4, board, new Player[] { red })
            .briefingReleased().isEmpty());
        assertTrue(board.positionOf(r1).isPresent());

        assertTrue(service.resolveTurn(red, (byte) 3, board, new Player[] { red })
            .briefingReleased().isEmpty());
        // The piece never left the board; the briefing expired via the ordinary
        // four-turn countdown, not via an early release.
        assertTrue(board.positionOf(r1).isPresent());
        assertTrue(r1.state() instanceof com.ludot.model.effect.Normal);
    }

    @Test
    public void effectCountdownTicksAtEndOfOwnerTurnExceptTheEffectRecipient()
    {
        // Real pipeline: R1 lands on the mystery cell at 13 and teleports to
        // BETA (seed 6 -> briefing). R2 carries an Energized that must tick.
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.changeDirection(Direction.CLOCKWISE);
        Piece r2 = new Piece(Colour.RED, (byte) 2);
        r2.changeDirection(Direction.CLOCKWISE);
        r2.applyEffect(new com.ludot.model.effect.Energized());
        board.place(r1, new StandardPath((byte) 10));
        board.place(r2, new StandardPath((byte) 30));
        board.updateMysteryCell(new com.ludot.model.board.cell.MysteryCell(
            new StandardPath((byte) 13), (byte) 4));

        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 3), List.of(r1, r2));
        LudoTurnResolutionService service = realService(
            new LudoMysteryCellService(new com.ludot.utils.random.DefaultRNG(6L)));

        // Turn 1: R1 lands on the mystery cell -> teleports to Beta with a
        // briefing that must NOT tick this turn (stays at 4). R2's Energized
        // ticks to 3.
        TurnOutcome first = service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        assertTrue(first.teleport().isPresent());
        assertTrue(first.teleport().get().statusApplied().isPresent());
        assertTrue(r1.state() instanceof com.ludot.model.effect.Briefing);
        assertEquals(4, ((com.ludot.model.effect.Briefing) r1.state()).turnsRemaining());
        assertTrue(r2.state() instanceof com.ludot.model.effect.Energized);

        // Turns 2-4: R2's Energized ticks 3 -> 2 -> 1 -> Normal; R1's briefing
        // ticks 4 -> 3 -> 2 -> 1 (still briefing after turn 4).
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        assertTrue(r2.state() instanceof com.ludot.model.effect.Normal);
        assertTrue(r1.state() instanceof com.ludot.model.effect.Briefing);

        // Turn 5: the briefing expires.
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        assertTrue(r1.state() instanceof com.ludot.model.effect.Normal);
    }

    @Test
    public void teleportCaptureSetsBonusRoll()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.changeDirection(Direction.CLOCKWISE);
        Piece victim = new Piece(Colour.GREEN, (byte) 1);
        victim.changeDirection(Direction.CLOCKWISE);
        board.place(r1, new StandardPath((byte) 10));
        board.place(victim, board.xCellFor(Colour.RED)); // red X = 26
        board.updateMysteryCell(new com.ludot.model.board.cell.MysteryCell(
            new StandardPath((byte) 13), (byte) 4));

        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 3), List.of(r1));
        LudoTurnResolutionService service = realService(
            new LudoMysteryCellService(new com.ludot.utils.random.DefaultRNG(2L))); // X

        TurnOutcome outcome = service.resolveTurn(red, (byte) 3, board, new Player[] { red });

        assertTrue(outcome.teleport().isPresent());
        assertTrue(outcome.teleport().get().capturedVictim().isPresent());
        assertSame(victim, outcome.teleport().get().capturedVictim().get());
        assertTrue(outcome.bonusRoll());
        assertTrue(board.positionOf(victim).isEmpty());
        assertEquals(1, r1.captureCount());
    }
}
