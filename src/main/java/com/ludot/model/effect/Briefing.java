package com.ludot.model.effect;

import com.ludot.config.constant.EffectConstants;


public class Briefing implements EffectState
{
    private byte turnsRemaining;
    private byte consecutiveRollCount;
    private boolean releasedEarly;


    public Briefing()
    {
        this.turnsRemaining = EffectConstants.BRIEFING_DURATION_ROUNDS;
        this.consecutiveRollCount = 0;
        this.releasedEarly = false;
    }

    @Override
    public byte adjustRoll(byte roll)
    {
        // Pure: T-13's triple-3 observation lives in observeRoll (the turn
        // service calls it once per owner turn), never here.
        return roll;
    }

    @Override
    public void observeRoll(byte roll)
    {
        if (roll == EffectConstants.BRIEFING_EARLY_RELEASE_TRIGGER_ROLL)
        {
            consecutiveRollCount++;
            if (consecutiveRollCount >= EffectConstants.BRIEFING_EARLY_RELEASE_CONSECUTIVE_COUNT)
            {
                releasedEarly = true;
            }
        }
        else
        {
            consecutiveRollCount = 0;
        }
    }

    @Override
    public boolean canMove()
    {
        return false;
    }

    @Override
    public EffectState afterTurnsElapsed()
    {
        turnsRemaining--;
        return (turnsRemaining > 0 && !releasedEarly) ? this : new Normal();
    }

    public boolean isReleasedEarly()
    {
        return releasedEarly;
    }

    public byte turnsRemaining()
    {
        return turnsRemaining;
    }

    public byte consecutiveRollCount()
    {
        return consecutiveRollCount;
    }
}
