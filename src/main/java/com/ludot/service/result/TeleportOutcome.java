package com.ludot.service.result;


import java.util.Optional;
import com.ludot.model.config.enums.TeleportDestination;
import com.ludot.model.effect.EffectState;


public class TeleportOutcome
{
    private TeleportDestination destination;
    private Optional<EffectState> statusApplied;
    private boolean triggeredReset;
}
