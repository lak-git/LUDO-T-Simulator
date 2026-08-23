package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.BlockAvoidanceRule;
import com.ludot.model.player.rule.CaptureFirstRule;
import com.ludot.model.player.rule.PriorityRule;
import com.ludot.model.player.rule.SinglePieceOnBoardRule;


public class RedStrategy extends AbstractPlayerStrategy
{
    // Assignment 2.1.1: aggressive capturer (any own piece may capture) that
    // keeps one piece on the path and avoids forming blocks unless unavoidable.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(
            new CaptureFirstRule(false),
            new SinglePieceOnBoardRule(),
            new BlockAvoidanceRule());
    }
}
