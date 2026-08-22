package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.PriorityRule;


public class GreenStrategy extends AbstractPlayerStrategy
{
    @Override
    protected List<PriorityRule> priorityRules()
    {
        // TODO: M2/M3 - EmptyBaseOnSixRule, PreferBlockFormationRule
        // (wins by blocking, keeps base empty, prefers moving block forward; Assignment.md Section 2.1.2)
        return List.of();
    }
}
