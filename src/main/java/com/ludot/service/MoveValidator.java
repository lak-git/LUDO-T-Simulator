package com.ludot.service;

import com.ludot.model.board.ROBoard;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.service.result.ValidationResult;


public interface MoveValidator
{
    /**
     * Validates an action. {@code homeGateOpen} is true when the T-7 capture
     * gate has opened for the acting colour (all opponents home for
     * HOME_GATE_BUFFER consecutive turns), waiving the capture requirement
     * for entering the home stretch.
     */
    ValidationResult validateMove(PlayerAction action, ROBoard board, byte roll, boolean homeGateOpen);
}
