package com.ludot.model.player.strategy;

import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.PlayerAction;


public interface PlayerStrategy
{
    PlayerAction decide(TurnContext context);
}
