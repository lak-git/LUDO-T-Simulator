package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.rule.BlockadeMoveRule;
import com.ludot.model.player.rule.EmptyBaseOnSixRule;
import com.ludot.model.player.rule.PreferBlockFormationRule;
import com.ludot.model.player.rule.PriorityRule;


public class GreenStrategy extends AbstractPlayerStrategy
{
    // Assignment 2.1.2: form blocks first, then move them (T-4), then keep the
    // base empty.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(
            new PreferBlockFormationRule(),
            new BlockadeMoveRule(),
            new EmptyBaseOnSixRule());
    }

    /**
     * Green breaks a block only when no non-blockade piece can use the roll:
     * non-blockade moves first, breaking moves last.
     */
    @Override
    protected PlayerAction fallbackMove(TurnContext context)
    {
        return super.fallbackMove(context);
    }
}
