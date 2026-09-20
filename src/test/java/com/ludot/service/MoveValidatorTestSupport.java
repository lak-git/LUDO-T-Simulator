package com.ludot.service;

import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Piece;


/** Shared helpers for the LudoMoveValidator test suite. */
final class MoveValidatorTestSupport
{
    private MoveValidatorTestSupport() { }

    static Piece piece(Colour colour, byte index, Direction direction)
    {
        Piece piece = new Piece(colour, index);
        piece.setDirection(direction);
        return piece;
    }
}
