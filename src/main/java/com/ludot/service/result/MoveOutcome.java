package com.ludot.service.result;

import java.util.Optional;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


public class MoveOutcome
{
    private final Piece piece;
    private final BoardPosition from;
    private final BoardPosition to;
    private final Optional<Piece> captured;
    private final Optional<Blockade> blockadeFormed;
    private final Optional<Blockade> capturedBlockade;


    /** Convenience: no single mover (e.g. a no-op or a blockade-as-unit move). */
    public MoveOutcome(BoardPosition from, BoardPosition to, Optional<Piece> captured,
                       Optional<Blockade> blockadeFormed)
    {
        this(null, from, to, captured, blockadeFormed, Optional.empty());
    }

    /** Convenience for blockade-as-unit moves that capture an opponent blockade (T-8). */
    public MoveOutcome(BoardPosition from, BoardPosition to, Optional<Piece> captured,
                       Optional<Blockade> blockadeFormed, Optional<Blockade> capturedBlockade)
    {
        this(null, from, to, captured, blockadeFormed, capturedBlockade);
    }

    public MoveOutcome(Piece piece, BoardPosition from, BoardPosition to, Optional<Piece> captured,
                       Optional<Blockade> blockadeFormed)
    {
        this(piece, from, to, captured, blockadeFormed, Optional.empty());
    }

    public MoveOutcome(Piece piece, BoardPosition from, BoardPosition to, Optional<Piece> captured,
                       Optional<Blockade> blockadeFormed, Optional<Blockade> capturedBlockade)
    {
        this.piece = piece;
        this.from = from;
        this.to = to;
        this.captured = captured;
        this.blockadeFormed = blockadeFormed;
        this.capturedBlockade = capturedBlockade;
    }

    /** The single piece that moved; null for no-ops and blockade-as-unit moves. */
    public Piece piece()
    {
        return piece;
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

    /** An equal-size opponent blockade captured by a moving blockade (T-8). */
    public Optional<Blockade> capturedBlockade()
    {
        return capturedBlockade;
    }
}
