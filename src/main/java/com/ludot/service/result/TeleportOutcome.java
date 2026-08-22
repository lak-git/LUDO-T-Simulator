package com.ludot.service.result;

import java.util.Optional;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.effect.EffectState;


public class TeleportOutcome
{
    private final Teleportation destination;
    private final Optional<EffectState> statusApplied;
    private final boolean triggeredReset;


    public TeleportOutcome(Teleportation destination, Optional<EffectState> statusApplied, boolean triggeredReset)
    {
        this.destination = destination;
        this.statusApplied = statusApplied;
        this.triggeredReset = triggeredReset;
    }

    public Teleportation destination()
    {
        return destination;
    }

    public Optional<EffectState> statusApplied()
    {
        return statusApplied;
    }

    public boolean triggeredReset()
    {
        return triggeredReset;
    }
}
