package com.ludot;

import com.ludot.config.constant.DiceConstants;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.utils.random.Coin;


private final RNG rng = new DefaultRNG(System.currentTimeMillis());
private final Dice dice = new Dice(rng, DiceConstants.SIDES);
private final Coin coin = new Coin(rng);

public class App 
{
    public static void main( String[] args )
    {
        
    }
}
