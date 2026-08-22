package com.ludot.service;

import java.util.Optional;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;


public interface BlockadeService
{
    Optional<Blockade> blockadeAt(BoardPosition position, ROBoard board);
    MoveOutcome moveBlockade(Blockade blockade, byte roll);
    void forceBreak(Blockade blockade, Piece pieceLeftBehind);
}
