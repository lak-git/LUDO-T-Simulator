package com.ludot.service.result;

import java.util.List;
import java.util.Optional;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.effect.EffectState;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/**
 * The result of a mystery-cell landing (T-11..T-15).
 * <ul>
 * <li>{@code targets} — the teleport hops in order; EMPTY when the teleport
 * was cancelled (opponent blockade at the destination).</li>
 * <li>{@code finalPosition} — where the piece ended up; empty for a cancelled
 * teleport AND for the BASE target (the view prints "Base" from targets).</li>
 * <li>{@code statusApplied} — the Alpha/Beta/Gamma effect, when one was applied.</li>
 * <li>{@code directionFlipped} — Gamma flipped the piece to counterclockwise.</li>
 * <li>{@code triggeredReset} — BASE teleport fully reset the piece (T-9).</li>
 * <li>{@code capturedVictim} — an opponent single piece captured at the
 * teleport destination.</li>
 * </ul>
 */
public class TeleportOutcome
{
    private final List<Teleportation> targets;
    private final Optional<BoardPosition> finalPosition;
    private final Optional<EffectState> statusApplied;
    private final boolean directionFlipped;
    private final boolean triggeredReset;
    private final Optional<Piece> capturedVictim;


    public TeleportOutcome(List<Teleportation> targets, Optional<BoardPosition> finalPosition,
                           Optional<EffectState> statusApplied, boolean directionFlipped,
                           boolean triggeredReset, Optional<Piece> capturedVictim)
    {
        this.targets = List.copyOf(targets);
        this.finalPosition = finalPosition;
        this.statusApplied = statusApplied;
        this.directionFlipped = directionFlipped;
        this.triggeredReset = triggeredReset;
        this.capturedVictim = capturedVictim;
    }

    /** A cancelled teleport: empty targets, nothing applied, board untouched. */
    public static TeleportOutcome cancelled()
    {
        return new TeleportOutcome(List.of(), Optional.empty(), Optional.empty(),
            false, false, Optional.empty());
    }

    /** Ordered teleport hops; EMPTY when the teleport was cancelled. */
    public List<Teleportation> targets()
    {
        return targets;
    }

    /** Where the piece ended up; empty for a cancelled teleport or the BASE target. */
    public Optional<BoardPosition> finalPosition()
    {
        return finalPosition;
    }

    public Optional<EffectState> statusApplied()
    {
        return statusApplied;
    }

    public boolean directionFlipped()
    {
        return directionFlipped;
    }

    public boolean triggeredReset()
    {
        return triggeredReset;
    }

    public Optional<Piece> capturedVictim()
    {
        return capturedVictim;
    }
}
