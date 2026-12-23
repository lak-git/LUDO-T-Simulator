package com.ludot.view.observer;

import java.util.List;
import java.util.Optional;
import com.ludot.model.board.cell.MysteryCell;


/** Published once per non-finished player after each full round. */
public record RoundStatusEvent(int roundNumber, List<PieceStatus> statuses,
                               Optional<MysteryCell> mysteryCell) implements GameEvent {}
