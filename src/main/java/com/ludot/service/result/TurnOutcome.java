package com.ludot.service.result;

import com.ludot.model.player.action.PlayerAction;


public class TurnOutcome
{
    private final PlayerAction action;
    private final ValidationResult validation;
    private final MoveOutcome move;
    private final boolean bonusRoll;
    private final boolean rollIgnored;


    public TurnOutcome(PlayerAction action, ValidationResult validation, MoveOutcome move,
                       boolean bonusRoll, boolean rollIgnored)
    {
        this.action = action;
        this.validation = validation;
        this.move = move;
        this.bonusRoll = bonusRoll;
        this.rollIgnored = rollIgnored;
    }

    public PlayerAction action()
    {
        return action;
    }

    public ValidationResult validation()
    {
        return validation;
    }

    /** Null when nothing was executed (no legal move, or the roll was ignored). */
    public MoveOutcome move()
    {
        return move;
    }

    public boolean bonusRoll()
    {
        return bonusRoll;
    }

    public boolean rollIgnored()
    {
        return rollIgnored;
    }
}
