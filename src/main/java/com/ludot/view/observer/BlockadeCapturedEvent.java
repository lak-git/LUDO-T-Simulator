package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Blockade;
import com.ludot.model.position.BoardPosition;


/** An equal-size blockade captured an opponent blockade (T-8). */
public record BlockadeCapturedEvent(Colour capturerColour, Blockade capturer, Colour capturedColour,
                                    Blockade captured, BoardPosition at,
                                    int capturedOnBoard, int capturedOnBase) implements GameEvent {}
