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

    /** Initial direction assignment on first base exit (T-1); direction is null until then. */
    public void setDirection(Direction direction)
    {
        this.direction = direction;
    }

    /** T-14: flips between CLOCKWISE and COUNTERCLOCKWISE (throws if the direction was never set). */
    public void flipDirection()
    {
        if (direction == null)
        {
            throw new IllegalStateException("Cannot flip a direction that was never set (piece has not exited base)");
        }
        this.direction = direction == Direction.CLOCKWISE ? Direction.COUNTERCLOCKWISE : Direction.CLOCKWISE;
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
