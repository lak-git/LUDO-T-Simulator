package com.ludot.model.effect;

import com.ludot.config.constant.EffectConstants;


public class Briefing implements EffectState
{
    private byte turnsRemaining;
    private byte consecutiveRollCount;

    
    public Briefing()
    {
        this.turnsRemaining = EffectConstants.BRIEFING_DURATION_ROUNDS;
        this.consecutiveRollCount = 0;
    }

    @Override
    public byte adjustRoll(byte roll) {
        // TODO: Need to Implement
        return roll;
    }

    @Override
    public boolean canMove() {
        return false;
    }

    @Override
    public EffectState afterTurnsElapsed() {
        // TODO: Need to Implement
        return this;
    }
}
