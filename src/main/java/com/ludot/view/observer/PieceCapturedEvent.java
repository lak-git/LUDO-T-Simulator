package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/** capturedOnBoard / capturedOnBase are the counts of the CAPTURED colour after the capture. */
public record PieceCapturedEvent(Colour capturerColour, Piece capturer, Colour capturedColour,
                                 Piece captured, BoardPosition at,
                                 int capturedOnBoard, int capturedOnBase) implements GameEvent {}
