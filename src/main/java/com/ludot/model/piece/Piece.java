package com.ludot.model.piece;

import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.effect.EffectState;
import com.ludot.model.position.BoardPosition;


public class Piece implements Movable
{
    public final Colour colour;
    public final byte index;
    private BoardPosition position;
    private Direction direction;
    private EffectState state;
    private byte captureCount;


    public Piece(Colour colour, byte index){
        // TODO: Need to implement
    }

    public void relocateTo(BoardPosition position){
        // TODO: Need to implement
    }

    public void resetToBase(){
        // TODO: Need to implement
    }

    public void recordCapture(){
        // TODO: Need to implement
    }

    public boolean hasCaptured(){
        return this.captureCount > 0;
    }

    public void changeDirection(Direction direction){
        this.direction = direction;
    }

    public void applyEffect(EffectState state){
        this.state = state;
    }
}
