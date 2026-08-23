package com.ludot.service.result;

import java.util.Optional;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/**
 * The outcome of validating an action. Besides the legality verdict it carries
 * the full RESOLUTION of the move (where the piece will actually land, what it
 * captures/joins, whether it crosses its approach cell), so the executor does
 * not recompute anything.
 */
public class ValidationResult
{
    private final boolean legal;
    private final Optional<Piece> blockingPiece;
    private final Optional<BoardPosition> partialMoveAllowed;
    private final Optional<BoardPosition> resolvedDestination;
    private final Optional<Piece> capturedPiece;
    private final Optional<Blockade> blockadeToJoin;
    private final boolean crossesApproach;


    public ValidationResult(boolean legal, Optional<Piece> blockingPiece, Optional<BoardPosition> partialMoveAllowed,
                            Optional<BoardPosition> resolvedDestination, Optional<Piece> capturedPiece,
                            Optional<Blockade> blockadeToJoin, boolean crossesApproach)
    {
        this.legal = legal;
        this.blockingPiece = blockingPiece;
        this.partialMoveAllowed = partialMoveAllowed;
        this.resolvedDestination = resolvedDestination;
        this.capturedPiece = capturedPiece;
        this.blockadeToJoin = blockadeToJoin;
        this.crossesApproach = crossesApproach;
    }

    /** Convenience for results with no resolution at all (illegal / no-legal-move). */
    public ValidationResult(boolean legal, Optional<Piece> blockingPiece, Optional<BoardPosition> partialMoveAllowed)
    {
        this(legal, blockingPiece, partialMoveAllowed, Optional.empty(), Optional.empty(), Optional.empty(), false);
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

    /** Where the piece will actually land after all resolution; empty for illegal-without-partial. */
    public Optional<BoardPosition> resolvedDestination()
    {
        return resolvedDestination;
    }

    /** Opponent single piece that will be captured by this move, if any. */
    public Optional<Piece> capturedPiece()
    {
        return capturedPiece;
    }

    /** Own blockade the mover will join, if any. */
    public Optional<Blockade> blockadeToJoin()
    {
        return blockadeToJoin;
    }

    /** True when the executed move path crosses the mover's own approach cell. */
    public boolean crossesApproach()
    {
        return crossesApproach;
    }
}
