package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.PriorityRule;


public class BlueStrategy extends AbstractPlayerStrategy
{
    @Override
    protected List<PriorityRule> priorityRules()
    {
        // TODO: M2/M3 - CyclicPieceSelectionRule, SeekOrAvoidMysteryCellRule
        // (random player, cyclic piece selection, seeks/avoids mystery cell by direction; Assignment.md Section 2.1.4)
        return List.of();
    }
}
