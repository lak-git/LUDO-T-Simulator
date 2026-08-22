package com.ludot.model.player.rule;

import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.PlayerAction;


public class SeekOrAvoidMysteryCellRule implements PriorityRule
{
    @Override
    public boolean isApplicable(TurnContext context)
    {
        // TODO: M2/M3
        return false;
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        throw new UnsupportedOperationException("M2/M3");
    }
}
