package com.ludot.model.player.strategy;

import com.ludot.model.player.TurnContext;
import com.ludot.model.player.strategy.PlayerStrategy;
import com.ludot.model.player.action.PlayerAction;


public abstract class AbstractPlayerStrategy implements PlayerStrategy
{
    protected abstract List<PriorityRule> priorityRules();
    
    protected abstract PlayerAction fallbackMove(TurnContext context);

    // TODO: Template Method
    @Override
    final PlayerAction decide(TurnContext context) {
        return;
    }
}
