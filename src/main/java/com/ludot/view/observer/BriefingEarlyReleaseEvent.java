package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;


/** Published when a briefing piece is released to base by three consecutive threes (T-13). */
public record BriefingEarlyReleaseEvent(Colour colour, Piece piece) implements GameEvent {}
