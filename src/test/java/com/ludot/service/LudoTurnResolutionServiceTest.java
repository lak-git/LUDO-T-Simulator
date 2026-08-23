package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.service.result.ValidationResult;


public class LudoTurnResolutionServiceTest
{
    private static final class FakePlayer implements Player
    {
        private final PlayerAction action;

        FakePlayer(PlayerAction action)
        {
            this.action = action;
        }

        @Override
        public Colour colour() { return Colour.RED; }

        @Override
        public List<Piece> pieces() { return List.of(); }

        @Override
        public PlayerAction decide(TurnContext context) { return action; }
    }

    private static final class FakeValidator implements MoveValidator
    {
        final ValidationResult result;
        PlayerAction lastAction;
        byte lastRoll;

        FakeValidator(ValidationResult result)
        {
            this.result = result;
        }

        @Override
        public ValidationResult validateMove(PlayerAction action, com.ludot.model.board.ROBoard board, byte roll)
        {
            this.lastAction = action;
            this.lastRoll = roll;
            return result;
        }
    }

    private static final class FakeExecutor implements MoveExecutor
    {
        final MoveOutcome outcome;
        PlayerAction lastAction;

        FakeExecutor(MoveOutcome outcome)
        {
            this.outcome = outcome;
        }

        @Override
        public MoveOutcome execute(PlayerAction action, com.ludot.model.board.Board board)
        {
            this.lastAction = action;
            return outcome;
        }
    }

    private final FourPlayerBoard board = new FourPlayerBoard();

    @Test
    public void happyPathFillsAllOutcomeFields()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        AdvancePiece action = new AdvancePiece(piece, (byte) 3);
        ValidationResult validation = legal();
        MoveOutcome move = new MoveOutcome(new StandardPath((byte) 10), new StandardPath((byte) 13),
            Optional.empty(), Optional.empty());

        FakeValidator validator = new FakeValidator(validation);
        FakeExecutor executor = new FakeExecutor(move);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor);

        TurnOutcome outcome = service.resolveTurn(new FakePlayer(action), (byte) 3, board);

        assertSame(action, outcome.action());
        assertSame(validation, outcome.validation());
        assertSame(move, outcome.move());
        assertFalse(outcome.bonusRoll());
        assertFalse(outcome.rollIgnored());
        assertSame(action, validator.lastAction);
        assertEquals((byte) 3, validator.lastRoll);
        assertSame(action, executor.lastAction);
    }

    @Test
    public void noLegalMoveIgnoresRollWithoutCallingExecutor()
    {
        FakeValidator validator = new FakeValidator(legal());
        FakeExecutor executor = new FakeExecutor(null);
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor);

        TurnOutcome outcome = service.resolveTurn(new FakePlayer(new NoLegalMove()), (byte) 2, board);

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
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor);

        Piece piece = new Piece(Colour.RED, (byte) 1);
        TurnOutcome outcome = service.resolveTurn(new FakePlayer(new AdvancePiece(piece, (byte) 3)), (byte) 3, board);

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
        LudoTurnResolutionService service = new LudoTurnResolutionService(validator, executor);

        TurnOutcome outcome = service.resolveTurn(new FakePlayer(new MoveFrombase(piece)), (byte) 6, board);

        assertTrue(outcome.bonusRoll());
        assertFalse(outcome.rollIgnored());
    }

    private static ValidationResult legal()
    {
        return new ValidationResult(true, Optional.empty(), Optional.empty());
    }
}
