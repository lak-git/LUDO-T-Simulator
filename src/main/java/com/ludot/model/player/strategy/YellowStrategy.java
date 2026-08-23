package com.ludot.model.player.strategy;

import java.util.List;
import com.ludot.model.player.rule.CaptureFirstRule;
import com.ludot.model.player.rule.EmptyBaseOnSixRule;
import com.ludot.model.player.rule.MoveClosestToHomeRule;
import com.ludot.model.player.rule.PriorityRule;


public class YellowStrategy extends AbstractPlayerStrategy
{
    // Assignment 2.1.3: empty base first, then captures, then closest-to-home.
    @Override
    protected List<PriorityRule> priorityRules()
    {
        return List.of(new EmptyBaseOnSixRule(), new CaptureFirstRule(), new MoveClosestToHomeRule());
    }
}
