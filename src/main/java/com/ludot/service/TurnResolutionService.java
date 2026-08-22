package com.ludot.service;

import com.ludot.model.board.Board;
import com.ludot.model.player.Player;
import com.ludot.service.result.TurnOutcome;

public interface TurnResolutionService
{
    TurnOutcome resolveTurn(Player player, byte roll, Board board);
}
