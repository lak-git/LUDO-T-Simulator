package com.ludot.service.result;

import java.util.Optional;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


public class ValidationResult
{
    private final boolean legal;
    private final Optional<Piece> blockingPiece;
    private final Optional<BoardPosition> partialMoveAllowed;


    public ValidationResult(boolean legal, Optional<Piece> blockingPiece, Optional<BoardPosition> partialMoveAllowed)
    {
        this.legal = legal;
        this.blockingPiece = blockingPiece;
        this.partialMoveAllowed = partialMoveAllowed;
    }

    public boolean isLegal()
    {
        return legal;
    }

    public Optional<Piece> blockingPiece()
    {
        return blockingPiece;
    }

    public Optional<BoardPosition> partialMoveAllowed()
    {
        return partialMoveAllowed;
    }
}
