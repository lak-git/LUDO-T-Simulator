package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.PriorityRule;


public class RedStrategy extends AbstractPlayerStrategy
{
    @Override
    protected List<PriorityRule> priorityRules()
    {
        // TODO: M2/M3 - CaptureFirstRule (closest-to-home tiebreak), SinglePieceOnBoardRule
        // (aggressive capturer, always keeps one piece on the path; Assignment.md Section 2.1.1)
        return List.of();
    }
}
