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
     * out. The spawn produced by this tick is made available to
     * {@link #spawnedThisRound()}.
     */
    void advanceClock(Board board);

    /**
     * The spawn produced by the most recent {@link #advanceClock(Board)} call,
     * otherwise empty. Temporally coupled to {@code advanceClock}: call it only
     * immediately after advancing the clock for the round being reported.
     */
    Optional<MysteryCell> spawnedThisRound();

    TeleportOutcome resolveLanding(Piece piece, Board board);
}
