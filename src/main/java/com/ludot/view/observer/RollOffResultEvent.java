package com.ludot.view.observer;

import java.util.List;
import com.ludot.config.enums.Colour;


public record RollOffResultEvent(Colour winner, List<Colour> rotationOrder) implements GameEvent {}
