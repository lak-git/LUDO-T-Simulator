package com.ludot.service;

import java.util.Optional;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;


public class LudoBlockadeService implements BlockadeService
{
    @Override
    public Optional<Blockade> blockadeAt(BoardPosition position, ROBoard board)
    {
        // TODO: M3
        return Optional.empty();
    }

    @Override
    public MoveOutcome moveBlockade(Blockade blockade, byte roll)
    {
        // TODO: M3
        return null;
    }

    @Override
    public void forceBreak(Blockade blockade, Piece pieceLeftBehind)
    {
        // TODO: M3
    }
}
