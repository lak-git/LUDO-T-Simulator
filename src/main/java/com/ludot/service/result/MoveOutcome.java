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


    public MoveOutcome(
        Piece piece, BoardPosition from, BoardPosition to, Optional<Piece> captured,
        Optional<Blockade> blockadeFormed, Optional<Blockade> capturedBlockade
    )
    {
        this.piece = piece;
        this.from = from;
        this.to = to;
        this.captured = captured;
        this.blockadeFormed = blockadeFormed;
        this.capturedBlockade = capturedBlockade;
    }

    /** Nothing moved (a no-op, or a blockade move too small to shift). */
    public static MoveOutcome noMove()
    {
        return new MoveOutcome(
            null, null, null, Optional.empty(), Optional.empty(), Optional.empty()
        );
    }

    /** A single piece moved (and optionally captured or formed a block). */
    public static MoveOutcome moved(
        Piece piece, BoardPosition from, BoardPosition to,
        Optional<Piece> captured, Optional<Blockade> blockadeFormed
    )
    {
        return new MoveOutcome(piece, from, to, captured, blockadeFormed, Optional.empty());
    }

    /** A blockade moved as a unit (optionally merging into an own blockade). */
    public static MoveOutcome moved(BoardPosition from, BoardPosition to, Optional<Blockade> blockadeFormed)
    {
        return new MoveOutcome(null, from, to, Optional.empty(), blockadeFormed, Optional.empty());
    }

    /** A blockade captured an opponent single piece (every participant counts the capture). */
    public static MoveOutcome captured(BoardPosition from, BoardPosition to, Piece victim)
    {
        return new MoveOutcome(null, from, to, Optional.of(victim), Optional.empty(), Optional.empty());
    }

    /** A blockade captured an equal-size opponent blockade (T-8). */
    public static MoveOutcome blockadeCaptured(BoardPosition from, BoardPosition to, Blockade capturedBlockade)
    {
        return new MoveOutcome(null, from, to, Optional.empty(), Optional.empty(), Optional.of(capturedBlockade));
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
