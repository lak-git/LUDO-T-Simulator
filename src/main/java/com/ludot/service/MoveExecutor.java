package com.ludot.service;

import com.ludot.model.board.Board;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.service.result.MoveOutcome;


public interface MoveExecutor 
{
    MoveOutcome execute(PlayerAction action, Board board);
}
