package com.ludot.service;

import java.util.List;
import java.util.Optional;
import com.ludot.model.board.Board;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.player.Player;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;


public interface BlockadeService
{
    Optional<Blockade> blockadeAt(BoardPosition position, ROBoard board);

    MoveOutcome moveBlockade(Blockade blockade, byte roll, Board board, boolean homeGateOpen);

    List<MoveOutcome> forceBreak(Player player, Board board);
}
