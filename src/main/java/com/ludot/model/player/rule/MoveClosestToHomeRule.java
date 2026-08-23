package com.ludot.model.player.rule;

import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


/**
 * Yellow: advance the on-board piece with the smallest remaining distance to its
 * own home. Ties resolve to the lowest piece index.
 */
public class MoveClosestToHomeRule implements PriorityRule
{
    @Override
    public boolean isApplicable(TurnContext context)
    {
        return bestPiece(context).isPresent();
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        return new AdvancePiece(bestPiece(context).orElseThrow(), context.roll());
    }

    private Optional<Piece> bestPiece(TurnContext context)
    {
        Piece best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Piece piece : context.player().pieces())
        {
            Optional<BoardPosition> from = context.board().positionOf(piece);
            if (from.isEmpty())
            {
                continue;
            }
            Optional<BoardPosition> destination = context.board().destinationAfter(from.get(), context.roll(), piece.colour);
            if (destination.isEmpty() || blockedByOwnPiece(destination.get(), piece, context.board()))
            {
                continue;
            }
            int distance = remainingDistanceToHome(from.get(), piece.colour, context.board());
            if (distance < bestDistance)
            {
                best = piece;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    private boolean blockedByOwnPiece(BoardPosition destination, Piece mover, ROBoard board)
    {
        Optional<Movable> occupant = board.occupantAt(destination);
        return occupant.isPresent() && occupant.get() instanceof Piece piece && piece.colour == mover.colour;
    }

    private int remainingDistanceToHome(BoardPosition position, com.ludot.config.enums.Colour colour, ROBoard board)
    {
        if (position instanceof StandardPath path)
        {
            int approach = ((StandardPath) board.approachCellFor(colour)).cellIndex();
            int toApproach = (approach - path.cellIndex() + BoardConstants.STANDARD_PATH_LENGTH)
                % BoardConstants.STANDARD_PATH_LENGTH;
            return toApproach + 6;
        }
        if (position instanceof HomeStretch stretch)
        {
            return BoardConstants.HOME_STRETCH_LENGTH - stretch.offset();
        }
        return 0;
    }
}
