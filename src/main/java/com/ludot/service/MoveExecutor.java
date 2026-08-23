package com.ludot.service;

import com.ludot.model.board.Board;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.ValidationResult;


public interface MoveExecutor 
{
    /** Executes a validated action using the validator's resolution (no recomputation). */
    MoveOutcome execute(PlayerAction action, ValidationResult validation, Board board);
}
