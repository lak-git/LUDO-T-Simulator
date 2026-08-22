package com.ludot.service.result;


import java.util.Optional;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.effect.EffectState;


public class TeleportOutcome
{
    private Teleportation destination;
    private Optional<EffectState> statusApplied;
    private boolean triggeredReset;
}
