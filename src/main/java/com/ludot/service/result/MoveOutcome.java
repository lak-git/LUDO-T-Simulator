package com.ludot.service.result;

import java.util.Optional;
import com.ludot.model.board.BoardPosition;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;


public class MoveOutcome
{
    private BoardPosition from;
    private BoardPosition to;
    private Optional<Piece> captured;
    private Optional<Blockade> blockadeFormed;
}
