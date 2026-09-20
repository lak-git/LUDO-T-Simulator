package com.ludot.service.result;

import java.util.Optional;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Blockade;
import com.ludot.model.position.BoardPosition;


/** The movement part of a blockade move (T-4/T-8), carried inside a {@link TurnOutcome}. */
public record BlockadeMoveReport(
    Optional<Blockade> movedBlockade,
    BoardPosition from, BoardPosition to,
    byte units, Direction direction
) {}
