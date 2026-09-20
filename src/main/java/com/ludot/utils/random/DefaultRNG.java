package com.ludot.utils.random;

import java.util.Random;


public class DefaultRNG implements RNG
{
    private final Random random;

    public DefaultRNG(long seed)
    {
        this.random = new Random(seed);
    }

    @Override
    public int nextIntBounded(int bound)
    {
        return random.nextInt(bound);
    }

}
