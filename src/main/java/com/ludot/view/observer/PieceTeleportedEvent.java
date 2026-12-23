package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;
import com.ludot.service.result.TeleportOutcome;


/**
 * Published when a piece lands on the mystery cell and teleports (T-11..T-15).
 * The full {@link TeleportOutcome} (targets, final position, effect, direction
 * flip, reset, captured victim) is embedded; the view renders it directly.
 */
public record PieceTeleportedEvent(Colour colour, Piece piece, TeleportOutcome teleport) implements GameEvent {}
