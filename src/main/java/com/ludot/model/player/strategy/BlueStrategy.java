package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.CyclicPieceSelectionRule;
import com.ludot.model.player.rule.PriorityRule;


public class BlueStrategy extends AbstractPlayerStrategy
{
    // The cyclic selector is stateful: constructed once per strategy instance.
    private final CyclicPieceSelectionRule cyclicRule = new CyclicPieceSelectionRule();

    // Assignment 2.1.4: cyclic piece selection. Mystery-cell preference is M4.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(cyclicRule);
    }
}
