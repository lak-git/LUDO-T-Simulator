package com.ludot.model.effect;


public interface EffectState
{
    public byte adjustRoll(byte roll);

    public boolean canMove();

    public EffectState afterTurnsElapsed();
}
