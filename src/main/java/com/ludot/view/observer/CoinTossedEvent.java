package com.ludot.view.observer;

import com.ludot.config.enums.Colour;
import com.ludot.config.enums.CoinSide;


/** Published after a base exit when the direction-determining coin is tossed (T-1). */
public record CoinTossedEvent(Colour colour, CoinSide side) implements GameEvent {}
