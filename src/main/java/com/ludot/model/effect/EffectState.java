package com.ludot.model.effect;


public interface EffectState
{
    /**
     * MUST be pure: roll in, adjusted roll out, no side effects. Used by BOTH
     * the validator (real movement) and the strategies (move prediction), so
     * any statefulness here would double-fire.
     */
    public byte adjustRoll(byte roll);

    public boolean canMove();

    public EffectState afterTurnsElapsed();

    /**
     * Per-player-roll observation hook: called exactly once per owner turn by
     * the turn service. Defaults to no-op; stateful effects (Briefing) observe
     * the roll here instead of inside {@link #adjustRoll(byte)}.
     */
    default void observeRoll(byte roll)
    {
    }
}
