package com.ludot.service.result;

import java.util.Optional;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


public class ValidationResult
{
    private boolean result;
    private Optional<Piece> blockingPiece;
    private Optional<BoardPosition> partialMoveAllowed;
}
