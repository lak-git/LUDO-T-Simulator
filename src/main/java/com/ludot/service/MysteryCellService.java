package com.ludot.service;

import java.util.Optional;
import com.ludot.model.board.Board;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Piece;
import com.ludot.service.result.TeleportOutcome;

public interface MysteryCellService
{
    /**
     * Called by the engine at every round boundary: ticks the spawn clock,
     * decrements the active mystery cell, and respawns when its lifespan runs
     * out. Returns the newly spawned cell when a spawn happened THIS round,
     * otherwise Optional.empty().
     */
    Optional<MysteryCell> onRoundElapsed(Board board);

    TeleportOutcome resolveLanding(Piece piece, Board board);
}
