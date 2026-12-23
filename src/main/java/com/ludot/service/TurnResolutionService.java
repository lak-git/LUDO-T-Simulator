package com.ludot.service;

import com.ludot.model.board.Board;
import com.ludot.model.player.Player;
import com.ludot.service.result.TurnOutcome;


public interface TurnResolutionService
{
    /**
     * Resolves one turn. {@code players} is the full four-player roster: the
     * T-7 home-gate buffer counts how many consecutive turns all 12 pieces of
     * the OTHER players have been Home.
     */
    TurnOutcome resolveTurn(Player player, byte roll, Board board, Player[] players);

    /** T-6: resolves the forced blockade break after a third consecutive six. */
    TurnOutcome resolveForcedBreak(Player player, Board board);
}
