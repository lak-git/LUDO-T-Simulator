package com.ludot.view.observer;


/** Published once after each full round, immediately following the per-player round statuses. */
public record RoundCompletedEvent(int roundNumber) implements GameEvent {}
