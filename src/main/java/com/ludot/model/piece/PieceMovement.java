package com.ludot.model.piece;

import com.ludot.model.position.BoardPosition;


public record PieceMovement(Piece piece, BoardPosition from, BoardPosition to) {}
