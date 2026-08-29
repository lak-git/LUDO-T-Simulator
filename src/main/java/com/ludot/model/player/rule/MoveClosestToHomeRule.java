package com.ludot.model.player.rule;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;


/**
 * Yellow: advance the on-board piece with the smallest direction-aware
 * remaining distance to its own home. Blockade members are breaking-move
 * candidates (T-5) AFTER single pieces. Ties resolve to the lowest piece index.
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
        // Single pieces first, then blockade members (breaking moves).
        Piece best = bestAmong(AbstractPlayerStrategy.nonBlockadedPieces(context.player(), context.board()),
            context);
        if (best == null)
        {
            best = bestAmong(blockadeMembers(context), context);
        }
        return Optional.ofNullable(best);
    }

    private Piece bestAmong(List<Piece> pieces, TurnContext context)
    {
        Piece best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Piece piece : pieces)
        {
            byte steps = AbstractPlayerStrategy.adjustedSteps(piece, context.roll());
            if (steps == 0
                || AbstractPlayerStrategy.fullLegalDestination(context.board(), piece, steps).isEmpty())
            {
                continue;
            }
            int distance = AbstractPlayerStrategy.remainingDistanceToHome(piece, context.board());
            if (distance < bestDistance)
            {
                best = piece;
                bestDistance = distance;
            }
        }
        return best;
    }

    private List<Piece> blockadeMembers(TurnContext context)
    {
        List<Piece> members = new ArrayList<>();
        for (Piece piece : context.player().pieces())
        {
            if (AbstractPlayerStrategy.isBlockadeMember(piece, context.board()))
            {
                members.add(piece);
            }
        }
        return members;
    }
}
