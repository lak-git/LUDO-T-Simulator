package com.ludot.model.effect;


public class Normal implements EffectState
{
    @Override
    public byte adjustRoll(byte roll)
    {
        return roll;
    }

    @Override
    public boolean canMove()
    {
        return true;
    }

    @Override
    public EffectState afterTurnsElapsed()
    {
        return this;
    }
}
