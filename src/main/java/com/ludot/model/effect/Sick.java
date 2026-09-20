package com.ludot.model.effect;

import com.ludot.config.constant.EffectConstants;


public class Sick implements EffectState
{
    private byte turnsRemaining;


    public Sick()
    {
        this.turnsRemaining = EffectConstants.SICK_DURATION_TURNS;
    }

    @Override
    public byte adjustRoll(byte roll)
    {
        return (byte) (roll / 2);
    }

    @Override
    public boolean canMove()
    {
        return true;
    }

    @Override
    public EffectState advanceTurn()
    {
        turnsRemaining--;
        return turnsRemaining > 0 ? this : new Normal();
    }
}
