package com.ludot.model.effect;

import com.ludot.config.constant.EffectConstants;


public class Energized implements EffectState
{
    private byte turnsRemaining;


    public Energized(){
        this.turnsRemaining = EffectConstants.ENERGIZED_DURATION_TURNS;
    }

    @Override
    public byte adjustRoll(byte roll){
        return (byte) (roll * 2);
    }

    @Override
    public boolean canMove(){
        return true;
    }

    @Override
    public EffectState afterTurnsElapsed(){
        // TODO: Need to Implement
        return this;
    }
}