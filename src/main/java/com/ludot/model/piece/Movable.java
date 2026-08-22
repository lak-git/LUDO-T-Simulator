package com.ludot.model.piece;

import com.ludot.config.enums.Direction;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.effect.EffectState;


public interface Movable
{
    Relocation moveBy(byte cells);

    void relocateTo(BoardPosition position);

    void changeDirection(Direction direction);

    void applyEffect(EffectState state);
}
