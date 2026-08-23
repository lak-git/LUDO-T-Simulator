package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/**
 * piece is null when the player simply has no legal move (strategy returned
 * NoLegalMove); blockingPiece may be null. from/to are null when no specific
 * move was being attempted. partialTo is non-null when a partial move to the
 * cell before the block was executed (T-3).
 */
public record PieceBlockedEvent(Colour colour, Piece piece, BoardPosition from, BoardPosition to,
                                Piece blockingPiece, BoardPosition partialTo) implements GameEvent {}
