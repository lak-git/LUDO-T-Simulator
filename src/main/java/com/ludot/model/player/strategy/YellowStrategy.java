package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.CaptureFirstRule;
import com.ludot.model.player.rule.EmptyBaseOnSixRule;
import com.ludot.model.player.rule.MoveClosestToHomeRule;
import com.ludot.model.player.rule.PriorityRule;


public class YellowStrategy extends AbstractPlayerStrategy
{
    // Assignment 2.1.3: empty base first, then captures with NEEDY pieces only
    // (captureCount == 0), then the closest-to-home piece.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(
            new EmptyBaseOnSixRule(),
            new CaptureFirstRule(true),
            new MoveClosestToHomeRule());
    }
}
