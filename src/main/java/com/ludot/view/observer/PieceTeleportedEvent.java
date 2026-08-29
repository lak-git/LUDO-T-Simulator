package com.ludot.view.observer;

import java.util.List;
import java.util.Optional;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.effect.EffectState;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/**
 * Published when a piece lands on the mystery cell and teleports (T-11..T-15).
 * {@code finalPosition} is null for the BASE target (the view prints "Base"
 * from triggeredReset).
 */
public record PieceTeleportedEvent(Colour colour, Piece piece, List<Teleportation> targets,
                                   BoardPosition finalPosition, Optional<EffectState> statusApplied,
                                   boolean directionFlipped, boolean triggeredReset,
                                   Optional<Piece> capturedVictim) implements GameEvent {}
