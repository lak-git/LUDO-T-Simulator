package com.ludot.service;

import java.util.List;
import java.util.Optional;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.Board;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.player.Player;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;


public interface BlockadeService
{
    Optional<Blockade> blockadeAt(BoardPosition position, ROBoard board);

    /** T-4: moves the whole blockade; roll < size leaves it in place (no-op outcome). */
    MoveOutcome moveBlockade(Blockade blockade, byte roll, Board board, Colour colour, boolean homeGateOpen);

    /** T-6: breaks the player's oldest blockade; returns one outcome per leaver. */
    List<MoveOutcome> forceBreak(Player player, Board board);
}
