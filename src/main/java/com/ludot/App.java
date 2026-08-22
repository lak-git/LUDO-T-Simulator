package com.ludot;

import com.ludot.config.constant.DiceConstants;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.utils.random.RNG;
import com.ludot.utils.random.Coin;


public class App 
{
    private final RNG rng = new DefaultRNG(System.currentTimeMillis());
    private final Dice dice = new Dice(rng, DiceConstants.SIDES);
    private final Coin coin = new Coin(rng);
    
    public static void main( String[] args )
    {
        
    }
}
