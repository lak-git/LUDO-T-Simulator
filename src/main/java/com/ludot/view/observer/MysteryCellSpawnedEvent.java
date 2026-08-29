package com.ludot.view.observer;

import com.ludot.model.position.BoardPosition;


/** Published when the mystery cell spawns or respawns (T-10). */
public record MysteryCellSpawnedEvent(BoardPosition location, byte rounds) implements GameEvent {}
