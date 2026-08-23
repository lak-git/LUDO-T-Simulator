package com.ludot.service;

import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.ValidationResult;


public class LudoMoveValidator implements MoveValidator
{
    @Override
    public ValidationResult validateMove(PlayerAction action, ROBoard board, byte roll)
    {
        return switch (action)
        {
            case MoveFrombase move ->
            {
                Piece piece = move.piece();
                BoardPosition xCell = board.xCellFor(piece.colour);
                Optional<Piece> ownBlocker = ownPieceAt(xCell, piece.colour, board);
                // Rule 4: base exit needs a six. Rule 7: X may not hold the mover's
                // OWN piece (an opponent there is captured on exit).
                boolean legal = roll == DiceConstants.VALUE_TO_LEAVE_BASE && ownBlocker.isEmpty();
                yield new ValidationResult(legal, ownBlocker, Optional.empty());
            }
            case AdvancePiece advance -> validateAdvance(advance, board, roll);
            case NoLegalMove none -> new ValidationResult(true, Optional.empty(), Optional.empty());
        };
    }

    private ValidationResult validateAdvance(AdvancePiece advance, ROBoard board, byte roll)
    {
        Piece piece = advance.piece();
        Optional<BoardPosition> from = board.positionOf(piece);
        if (from.isEmpty())
        {
            // Not on the board (still in base or already home): cannot advance.
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }

        Optional<BoardPosition> destination = board.destinationAfter(from.get(), roll, piece.colour);
        if (destination.isEmpty())
        {
            // Overshoot past Home, or other impossible geometry (Rule 10).
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }

        Optional<Piece> ownBlocker = ownPieceAt(destination.get(), piece.colour, board);
        // Rule 7: landing on one's own piece is not permitted. An opponent at the
        // destination is valid (Rule 6 capture happens in the executor).
        return new ValidationResult(ownBlocker.isEmpty(), ownBlocker, Optional.empty());
    }

    private Optional<Piece> ownPieceAt(BoardPosition position, com.ludot.config.enums.Colour colour, ROBoard board)
    {
        Optional<Movable> occupant = board.occupantAt(position);
        if (occupant.isPresent() && occupant.get() instanceof Piece piece && piece.colour == colour)
        {
            return Optional.of(piece);
        }
        return Optional.empty();
    }
}
