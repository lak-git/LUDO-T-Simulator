package com.ludot.model.player.strategy;

import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.rule.PriorityRule;
import com.ludot.model.position.BoardPosition;


public abstract class AbstractPlayerStrategy implements PlayerStrategy
{
    // Cached so stateful rules (e.g. Blue's cyclic selector) are constructed once
    // per strategy instance; the Template Method below stays final.
    private List<PriorityRule> rules;

    protected abstract List<PriorityRule> priorityRules();

    @Override
    public final PlayerAction decide(TurnContext context)
    {
        if (rules == null)
        {
            rules = priorityRules();
        }
        for (PriorityRule rule : rules)
        {
            if (rule.isApplicable(context))
            {
                return rule.apply(context);
            }
        }
        return fallbackMove(context);
    }

    /**
     * Shared fallback (Rule 7): advance the lowest-index piece that has a legal
     * on-board move; if none and a six was rolled, exit the lowest-index base
     * piece; otherwise pass the turn. On-board advances take priority over base exit.
     */
    protected PlayerAction fallbackMove(TurnContext context)
    {
        for (Piece piece : context.player().pieces())
        {
            Optional<BoardPosition> from = context.board().positionOf(piece);
            if (from.isEmpty())
            {
                continue;
            }
            Optional<BoardPosition> destination = context.board().destinationAfter(from.get(), context.roll(), piece.colour);
            if (destination.isPresent() && !blockedByOwnPiece(destination.get(), piece, context.board()))
            {
                return new AdvancePiece(piece, context.roll());
            }
        }

        if (context.roll() == DiceConstants.VALUE_TO_LEAVE_BASE)
        {
            for (Piece piece : context.player().pieces())
            {
                if (context.board().positionOf(piece).isEmpty() && !context.board().isAtHome(piece))
                {
                    return new MoveFrombase(piece);
                }
            }
        }
        return new NoLegalMove();
    }

    private boolean blockedByOwnPiece(BoardPosition destination, Piece mover, com.ludot.model.board.ROBoard board)
    {
        Optional<Movable> occupant = board.occupantAt(destination);
        return occupant.isPresent() && occupant.get() instanceof Piece piece && piece.colour == mover.colour;
    }
}
