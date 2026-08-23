package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.EmptyBaseOnSixRule;
import com.ludot.model.player.rule.PriorityRule;


public class GreenStrategy extends AbstractPlayerStrategy
{
    // Assignment 2.1.2: keep the base empty. Block rules arrive in M3.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(new EmptyBaseOnSixRule());
    }
}
