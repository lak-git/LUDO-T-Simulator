package com.ludot.view.observer;

import com.ludot.config.enums.Colour;


public record PlayerAnnouncedEvent(Colour colour) implements GameEvent {}
