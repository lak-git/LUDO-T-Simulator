package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.rule.PriorityRule;


public abstract class AbstractPlayerStrategy implements PlayerStrategy
{
    protected abstract List<PriorityRule> priorityRules();

    @Override
    public final PlayerAction decide(TurnContext context)
    {
        for (PriorityRule rule : priorityRules())
        {
            if (rule.isApplicable(context))
            {
                return rule.apply(context);
            }
        }
        return fallbackMove(context);
    }

    protected PlayerAction fallbackMove(TurnContext context)
    {
        // TODO: M2 - real fallback logic (Rule 7 ignore-and-pass / advance-only-active-piece)
        return new NoLegalMove();
    }
}
