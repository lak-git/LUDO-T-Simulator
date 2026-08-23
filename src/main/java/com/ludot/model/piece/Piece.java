package com.ludot.model.piece;

import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.effect.EffectState;
import com.ludot.model.effect.Normal;


public final class Piece implements Movable
{
    public final Colour colour;
    public final byte index;
    private Direction direction;
    private EffectState state;
    private byte captureCount;
    private byte approachPassCount;


    public Piece(Colour colour, byte index)
    {
        this.colour = colour;
        this.index = index;
        this.direction = null;
        this.state = new Normal();
        this.captureCount = 0;
        this.approachPassCount = 0;
    }

    public Direction direction()
    {
        return direction;
    }

    public void changeDirection(Direction direction)
    {
        this.direction = direction;
    }

    public EffectState state()
    {
        return state;
    }

    public void applyEffect(EffectState state)
    {
        this.state = state;
    }

    public byte captureCount()
    {
        return captureCount;
    }

    public void recordCapture()
    {
        captureCount++;
    }

    public boolean hasCaptured()
    {
        return captureCount > 0;
    }

    public byte approachPassCount()
    {
        return approachPassCount;
    }

    /** Called by the executor whenever a move's path crosses the piece's own approach cell.
     *  Saturates instead of overflowing: only "passed at least once" matters (T-7). */
    public void incrementApproachPassCount()
    {
        if (approachPassCount < Byte.MAX_VALUE)
        {
            approachPassCount++;
        }
    }

    public void resetToBase()
    {
        this.direction = null;
        this.state = new Normal();
        this.captureCount = 0;
        this.approachPassCount = 0;
    }
}
