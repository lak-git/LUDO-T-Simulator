package com.ludot.model.piece;

import java.util.List;
import com.ludot.config.enums.Direction;
import com.ludot.model.effect.EffectState;
import com.ludot.model.position.BoardPosition;


public class Blockade implements Movable
{
    private List<Piece> occupants;
    private BoardPosition position;
    private Direction direction;
    private EffectState state;


    public void relocateTo(BoardPosition position){
        // TODO: Need to implement
    }

    public void changeDirection(Direction direction){
        this.direction = direction;
    }

    public void applyEffect(EffectState state){
        this.state = state;
    }
}
