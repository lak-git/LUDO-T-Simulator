package com.ludot.utils.random;

public class Dice
{
    private final RNG engine;
    public final byte sides;

    public Dice(RNG engine, byte sides)
    {
        this.engine = engine;
        this.sides = sides;
    }

    public byte roll()
    {
        return (byte) (engine.nextIntBounded(sides) + 1);
    }
}
