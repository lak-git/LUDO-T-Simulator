package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Blockade;
import com.ludot.model.position.BoardPosition;


/** Two (or more, via growth) pieces of one colour now share a cell (T-3). */
public record BlockadeFormedEvent(Colour colour, Blockade blockade, BoardPosition at) implements GameEvent {}
