package com.ludot.view.observer;

import com.ludot.config.enums.Colour;


public record DiceRolledEvent(Colour colour, byte value) implements GameEvent {}
