package com.ludot.service;

import com.ludot.model.board.ROBoard;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.service.result.ValidationResult;


public interface MoveValidator
{
    ValidationResult validateMove(PlayerAction action, ROBoard board, byte roll);
}
