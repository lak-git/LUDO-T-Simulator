package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.PriorityRule;


public class YellowStrategy extends AbstractPlayerStrategy
{
    @Override
    protected List<PriorityRule> priorityRules()
    {
        // TODO: M2/M3 - EmptyBaseOnSixRule, capture-within-range rule, MoveClosestToHomeRule
        // (prioritises winning, empty base, captures only when needed; Assignment.md Section 2.1.3)
        return List.of();
    }
}
