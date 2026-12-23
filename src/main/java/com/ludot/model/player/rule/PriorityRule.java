package com.ludot.model.player.rule;

import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.PlayerAction;


public interface PriorityRule
{
    boolean isApplicable(TurnContext context);

    PlayerAction apply(TurnContext context);
}
