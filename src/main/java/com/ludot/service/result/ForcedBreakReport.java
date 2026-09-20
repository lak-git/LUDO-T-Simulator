package com.ludot.service.result;

import java.util.List;
import com.ludot.model.piece.Blockade;


/** The leaver outcomes of a forced blockade break (T-6), carried inside a {@link TurnOutcome}. */
public record ForcedBreakReport(
    Blockade brokenBlockade, List<MoveOutcome> breakMoves,
    byte unitsEach, boolean applied
) {}
