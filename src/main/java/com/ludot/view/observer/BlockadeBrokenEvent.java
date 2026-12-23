package com.ludot.view.observer;

import java.util.List;
import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


/** A blockade was broken: voluntarily (T-5) or by force (T-6). */
public record BlockadeBrokenEvent(Colour colour, BoardPosition at, List<Piece> leavers, byte unitsEach,
                                  boolean byForce, Piece stayer) implements GameEvent {}
