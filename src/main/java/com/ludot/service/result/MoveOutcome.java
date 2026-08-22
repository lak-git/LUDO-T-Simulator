package com.ludot.service.result;

import java.util.Optional;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


public class MoveOutcome
{
    private final BoardPosition from;
    private final BoardPosition to;
    private final Optional<Piece> captured;
    private final Optional<Blockade> blockadeFormed;


    public MoveOutcome(BoardPosition from, BoardPosition to, Optional<Piece> captured, Optional<Blockade> blockadeFormed)
    {
        this.from = from;
        this.to = to;
        this.captured = captured;
        this.blockadeFormed = blockadeFormed;
    }

    public BoardPosition from()
    {
        return from;
    }

    public BoardPosition to()
    {
        return to;
    }

    public Optional<Piece> captured()
    {
        return captured;
    }

    public Optional<Blockade> blockadeFormed()
    {
        return blockadeFormed;
    }
}
