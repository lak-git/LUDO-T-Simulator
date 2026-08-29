package com.ludot.model.player.rule;

import java.util.List;
import java.util.Optional;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;
import com.ludot.model.position.BoardPosition;


/**
 * Red's block-avoidance (Assignment 2.1.1): prefer an advance that does NOT
 * form a block (landing on an own piece or own blockade is excluded) — the
 * lowest-index own single piece with such a legal advance is moved.
 */
public class BlockAvoidanceRule implements PriorityRule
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
        ROBoard board = context.board();
        List<Piece> singles = AbstractPlayerStrategy.nonBlockadedPieces(context.player(), board);
        for (Piece piece : singles)
        {
            byte steps = AbstractPlayerStrategy.adjustedSteps(piece, context.roll());
            if (steps == 0)
            {
                continue;
            }
            Optional<BoardPosition> destination =
                AbstractPlayerStrategy.fullLegalDestination(board, piece, steps);
            if (destination.isEmpty())
            {
                continue;
            }
            Optional<Movable> occupant = board.occupantAt(destination.get());
            boolean formsBlock = occupant.isPresent()
                && (occupant.get() instanceof Piece own && own.colour == piece.colour
                    || occupant.get() instanceof com.ludot.model.piece.Blockade blockade
                        && blockade.occupants().get(0).colour == piece.colour);
            if (!formsBlock)
            {
                return Optional.of(piece);
            }
        }
        return Optional.empty();
    }
}
