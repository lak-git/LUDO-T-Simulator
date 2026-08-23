package com.ludot.view.observer;

import com.ludot.config.enums.Colour;


public record PlayerWonEvent(Colour colour) implements GameEvent {}
