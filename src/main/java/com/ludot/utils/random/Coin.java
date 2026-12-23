package com.ludot.utils.random;

import com.ludot.config.enums.CoinSide;


public class Coin
{
    private final RNG engine;
    private final byte sides = 2;

    public Coin(RNG engine)
    {
        this.engine = engine;
    }

    public CoinSide toss()
    {
        return engine.nextIntBounded((int) sides) == 0 ? CoinSide.HEADS : CoinSide.TAILS;
    }
}
