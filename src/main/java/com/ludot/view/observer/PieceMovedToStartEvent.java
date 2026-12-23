package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;


/** onBoard / onBase are the counts of the moving colour AFTER the move. */
public record PieceMovedToStartEvent(Colour colour, Piece piece, int onBoard, int onBase) implements GameEvent {}
