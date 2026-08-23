package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.CaptureFirstRule;
import com.ludot.model.player.rule.PriorityRule;
import com.ludot.model.player.rule.SinglePieceOnBoardRule;


public class RedStrategy extends AbstractPlayerStrategy
{
    // Assignment 2.1.1: aggressive capturer that keeps one piece on the path.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(new CaptureFirstRule(), new SinglePieceOnBoardRule());
    }
}
