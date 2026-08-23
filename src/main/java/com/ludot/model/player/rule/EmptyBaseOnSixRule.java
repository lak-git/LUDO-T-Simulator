package com.ludot.model.player.rule;

import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.PlayerAction;


/**
 * Green/Yellow: on a six, exit the lowest-index piece that is still in the base.
 */
public class EmptyBaseOnSixRule implements PriorityRule
{
    @Override
    public boolean isApplicable(TurnContext context)
    {
        return context.roll() == DiceConstants.VALUE_TO_LEAVE_BASE && basePiece(context).isPresent();
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        return new MoveFrombase(basePiece(context).orElseThrow());
    }

    private Optional<Piece> basePiece(TurnContext context)
    {
        for (Piece piece : context.player().pieces())
        {
            if (context.board().positionOf(piece).isEmpty() && !context.board().isAtHome(piece))
            {
                return Optional.of(piece);
            }
        }
        return Optional.empty();
    }
}
