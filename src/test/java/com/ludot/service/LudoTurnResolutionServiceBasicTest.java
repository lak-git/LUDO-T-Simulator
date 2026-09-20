package com.ludot.service;

import static com.ludot.service.TurnResolutionTestSupport.FakeBlockadeService;
import static com.ludot.service.TurnResolutionTestSupport.FakeCoin;
import static com.ludot.service.TurnResolutionTestSupport.FakeExecutor;
import static com.ludot.service.TurnResolutionTestSupport.FakePlayer;
import static com.ludot.service.TurnResolutionTestSupport.FakeValidator;
import static com.ludot.service.TurnResolutionTestSupport.MYSTERY;
import static com.ludot.service.TurnResolutionTestSupport.legal;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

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
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.service.result.ValidationResult;


public class LudoTurnResolutionServiceBasicTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();

    @Test
    public void happyPathFillsAllOutcomeFields()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.setDirection(Direction.CLOCKWISE);
        AdvancePiece action = new AdvancePiece(piece, (byte) 3);
        ValidationResult validation = legal();
        MoveOutcome move = MoveOutcome.moved(new StandardPath((byte) 10), new StandardPath((byte) 13),
            Optional.empty());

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
        assertTrue(outcome.validation().legal());
        assertFalse(outcome.bonusRoll());
        assertNull(executor.lastAction);
    }

    @Test
    public void illegalValidationIgnoresRollWithoutCallingExecutor()
    {
        Piece blocker = new Piece(Colour.RED, (byte) 2);
        ValidationResult illegal = ValidationResult.rejected(Optional.of(blocker), Optional.empty());
        FakeValidator validator = new FakeValidator(illegal);
        FakeExecutor executor = new FakeExecutor(null);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Piece piece = new Piece(Colour.RED, (byte) 1);
        Player player = new FakePlayer(new AdvancePiece(piece, (byte) 3));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 3, board, new Player[] { player });

        assertTrue(outcome.rollIgnored());
        assertNull(outcome.move());
        assertFalse(outcome.validation().legal());
        assertNull(executor.lastAction);
    }

    @Test
    public void rollOfSixGrantsBonusRoll()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(
            MoveOutcome.moved(null, new StandardPath((byte) 26), Optional.empty()));
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.HEADS));

        Player player = new FakePlayer(new MoveFromBase(piece));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 6, board, new Player[] { player });

        assertTrue(outcome.bonusRoll());
        assertFalse(outcome.rollIgnored());
    }

    @Test
    public void moveFrombaseTossesHeadsAndSetsClockwiseBeforeExecute()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        MoveFromBase action = new MoveFromBase(piece);
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(
            MoveOutcome.moved(null, new StandardPath((byte) 26), Optional.empty()));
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
            MoveOutcome.moved(null, new StandardPath((byte) 26), Optional.empty()));
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor,
            new FakeBlockadeService(null), MYSTERY, new FakeCoin(CoinSide.TAILS));

        Player player = new FakePlayer(new MoveFromBase(piece));
        TurnOutcome outcome = service.resolveTurn(player, (byte) 6, board, new Player[] { player });

        assertSame(CoinSide.TAILS, outcome.coinSide());
        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());
    }

    @Test
    public void captureGrantsBonusRoll()
    {
        Piece victim = new Piece(Colour.GREEN, (byte) 1);
        MoveOutcome capture = MoveOutcome.captured(new StandardPath((byte) 10), new StandardPath((byte) 13), victim);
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
        MoveOutcome capture = MoveOutcome.blockadeCaptured(new StandardPath((byte) 10), new StandardPath((byte) 8), captured);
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

    @Test
    public void resolveForcedBreakWithBlockadeFillsBreakFields()
    {
        Piece first = new Piece(Colour.RED, (byte) 1);
        Piece second = new Piece(Colour.RED, (byte) 2);
        first.setDirection(Direction.CLOCKWISE);
        second.setDirection(Direction.CLOCKWISE);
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
}
