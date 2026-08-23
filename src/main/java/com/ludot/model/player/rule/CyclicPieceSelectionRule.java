package com.ludot.model.player.rule;

import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;


/**
 * Blue: cyclic piece selection. Each turn considers pieces starting from
 * nextIndex and rotates; the chosen piece's slot advances the cursor. Blockade
 * members count as movable (breaking moves, T-5) and legality is checked
 * direction-aware. Stateful — one instance per BlueStrategy.
 */
public class CyclicPieceSelectionRule implements PriorityRule
{
    private byte nextIndex;


    public CyclicPieceSelectionRule()
    {
        this.nextIndex = 0;
    }

    /** Test seam: start the cursor at a chosen slot. */
    public CyclicPieceSelectionRule(byte initialIndex)
    {
        this.nextIndex = initialIndex;
    }

    @Override
    public boolean isApplicable(TurnContext context)
    {
        return true;
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        List<Piece> pieces = context.player().pieces();
        for (int k = 0; k < pieces.size(); k++)
        {
            int candidate = (nextIndex + k) % pieces.size();
            Piece piece = pieces.get(candidate);

            Optional<Boolean> onBoard = context.board().positionOf(piece).isPresent()
                ? Optional.of(true) : Optional.empty();
            if (onBoard.isPresent())
            {
                if (AbstractPlayerStrategy.fullLegalDestination(context.board(), piece, context.roll()).isPresent())
                {
                    nextIndex = (byte) ((candidate + 1) % pieces.size());
                    return new AdvancePiece(piece, context.roll());
                }
            }
            else if (context.roll() == DiceConstants.VALUE_TO_LEAVE_BASE
                && !context.board().isAtHome(piece)
                && !AbstractPlayerStrategy.xHoldsOpponentBlockade(piece.colour, context.board()))
            {
                // In base and a six was rolled (and the exit is not blocked): exit.
                nextIndex = (byte) ((candidate + 1) % pieces.size());
                return new MoveFrombase(piece);
            }
        }
        // Nothing movable this turn: cursor stays where it is.
        return new NoLegalMove();
    }
}
