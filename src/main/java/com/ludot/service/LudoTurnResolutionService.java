package com.ludot.service;

import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.model.board.Board;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.service.result.ValidationResult;


public class LudoTurnResolutionService implements TurnResolutionService
{
    private final MoveValidator validator;
    private final MoveExecutor executor;


    public LudoTurnResolutionService(MoveValidator validator, MoveExecutor executor)
    {
        this.validator = validator;
        this.executor = executor;
    }

    @Override
    public TurnOutcome resolveTurn(Player player, byte roll, Board board)
    {
        TurnContext context = new TurnContext(roll, player, board);
        PlayerAction action = player.decide(context);
        boolean bonusRoll = roll == DiceConstants.VALUE_TO_LEAVE_BASE;

        if (action instanceof NoLegalMove)
        {
            // Rule 7: no legal move — the roll is ignored and the turn passes.
            ValidationResult legal = new ValidationResult(true, Optional.empty(), Optional.empty());
            return new TurnOutcome(action, legal, null, bonusRoll, true);
        }

        ValidationResult validation = validator.validateMove(action, board, roll);
        if (!validation.isLegal())
        {
            return new TurnOutcome(action, validation, null, bonusRoll, true);
        }

        MoveOutcome move = executor.execute(action, board);
        return new TurnOutcome(action, validation, move, bonusRoll, false);
    }
}
