package com.ludot.service;

import java.util.Optional;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;


/**
 * Executes validated actions; it does NOT validate (the facade validates first).
 */
public class LudoMoveExecutor implements MoveExecutor
{
    @Override
    public MoveOutcome execute(PlayerAction action, Board board)
    {
        return switch (action)
        {
            case MoveFrombase move -> executeExit(move, board);
            case AdvancePiece advance -> executeAdvance(advance, board);
            // Nothing executed: null from/to is the documented representation.
            case NoLegalMove none -> new MoveOutcome(null, null, Optional.empty(), Optional.empty());
        };
    }

    private MoveOutcome executeExit(MoveFrombase move, Board board)
    {
        Piece piece = move.piece();
        BoardPosition xCell = board.xCellFor(piece.colour);
        board.place(piece, xCell);
        // M2 has no coin toss; direction is fixed clockwise on exit (Rule 8).
        piece.changeDirection(Direction.CLOCKWISE);
        return new MoveOutcome(new Base(), xCell, Optional.empty(), Optional.empty());
    }

    private MoveOutcome executeAdvance(AdvancePiece advance, Board board)
    {
        Piece piece = advance.piece();
        BoardPosition from = board.positionOf(piece).orElseThrow();
        BoardPosition destination = board.destinationAfter(from, advance.cells(), piece.colour).orElseThrow();

        Optional<Piece> captured = Optional.empty();
        Optional<Movable> occupant = board.occupantAt(destination);
        if (occupant.isPresent() && occupant.get() instanceof Piece victim && victim.colour != piece.colour)
        {
            // Rule 6 capture: victim returns to base with all info reset (T-9).
            board.clear(destination);
            victim.resetToBase();
            captured = Optional.of(victim);
        }

        board.clear(from);
        // place() adds the piece to the finished set when destination is Home.
        board.place(piece, destination);
        return new MoveOutcome(from, destination, captured, Optional.empty());
    }
}
