package com.ludot.service;

import com.ludot.model.board.Board;
import com.ludot.model.piece.Piece;
import com.ludot.service.result.TeleportOutcome;

public interface MysteryCellService
{
    void onRoundElapsed(Board board);
    
    TeleportOutcome resolveLanding(Piece piece, Board board);
}
