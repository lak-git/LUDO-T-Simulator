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


    private ValidationResult(boolean legal, Optional<Piece> blockingPiece, Optional<BoardPosition> partialMoveAllowed,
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

    /** An illegal move: no resolution; {@code blockingPiece} identifies the blocker (empty for plain illegal). */
    public static ValidationResult rejected(Optional<Piece> blockingPiece, Optional<BoardPosition> partialMoveAllowed)
    {
        return new ValidationResult(false, blockingPiece, partialMoveAllowed,
            Optional.empty(), Optional.empty(), Optional.empty(), false);
    }

    /** A legal move resolving to {@code destination} and its capture/join/crossing side effects. */
    public static ValidationResult resolved(BoardPosition destination, Optional<Piece> captured,
                                            Optional<Blockade> joined, boolean crossesApproach)
    {
        return new ValidationResult(true, Optional.empty(), Optional.empty(),
            Optional.of(destination), captured, joined, crossesApproach);
    }

    /** A legal T-3 partial: stops at {@code partialTarget} just before {@code blockingPiece}. */
    public static ValidationResult resolvedPartial(Piece blockingPiece, BoardPosition partialTarget,
                                                   Optional<Piece> captured, Optional<Blockade> joined,
                                                   boolean crossesApproach)
    {
        return new ValidationResult(true, Optional.ofNullable(blockingPiece), Optional.of(partialTarget),
            Optional.of(partialTarget), captured, joined, crossesApproach);
    }

    /** A trivially-legal result with nothing to execute (NoLegalMove / ignore-and-pass). */
    public static ValidationResult noLegalMove()
    {
        return new ValidationResult(true, Optional.empty(), Optional.empty(),
            Optional.empty(), Optional.empty(), Optional.empty(), false);
    }

    public boolean legal()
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
