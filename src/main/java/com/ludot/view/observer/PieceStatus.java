package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/** A snapshot of one piece's location: Base(), Home(), StandardPath or HomeStretch. */
public record PieceStatus(Colour colour, Piece piece, BoardPosition location) {}
