package com.ludot.view.observer;

import com.ludot.config.enums.Colour;


/**
 * Published on the turn the T-7 home gate opens for a player: all pieces of
 * every other player have been Home for HOME_GATE_BUFFER consecutive turns,
 * so the capture gate is waived as an endgame deadlock last resort.
 */
public record HomeGateOpenedEvent(Colour colour) implements GameEvent {}
