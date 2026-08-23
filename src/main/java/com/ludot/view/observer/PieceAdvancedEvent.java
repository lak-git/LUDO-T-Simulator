package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


public record PieceAdvancedEvent(Colour colour, Piece piece, BoardPosition from, BoardPosition to,
                                 byte units, Direction direction) implements GameEvent {}
