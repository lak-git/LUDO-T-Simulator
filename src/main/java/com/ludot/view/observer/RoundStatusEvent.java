package com.ludot.view.observer;

import java.util.List;


/** Published once per non-finished player after each full round. */
public record RoundStatusEvent(int roundNumber, List<PieceStatus> statuses) implements GameEvent {}
