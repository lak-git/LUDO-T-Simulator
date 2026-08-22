package com.ludot.service.result;


public class TurnOutcome
{
    private final boolean bonusRoll;


    public TurnOutcome(boolean bonusRoll)
    {
        this.bonusRoll = bonusRoll;
    }

    public boolean bonusRoll()
    {
        return bonusRoll;
    }
}
