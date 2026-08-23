package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Blockade;
import com.ludot.model.position.BoardPosition;


/** A blockade moved as a unit (T-4). */
public record BlockadeMovedEvent(Colour colour, Blockade blockade, BoardPosition from, BoardPosition to,
                                 byte units, Direction direction) implements GameEvent {}
