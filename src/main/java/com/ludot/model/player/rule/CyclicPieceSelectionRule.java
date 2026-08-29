package com.ludot.model.player.rule;

import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;
import com.ludot.model.position.BoardPosition;


/**
 * Blue: cyclic piece selection. Each turn considers pieces starting from
 * nextIndex and rotates; the chosen piece's slot advances the cursor. Blockade
 * members count as movable (breaking moves, T-5) and legality is checked
 * direction-aware. Stateful — one instance per BlueStrategy.
 *
 * M4: the mystery-cell preference (2.1.4) ranks the candidates' moves: a
 * counterclockwise piece prefers (ranks first) a legal move landing ON the
 * mystery cell; a clockwise piece prefers a move NOT landing on it (a
 * mystery-landing move ranks last; if ALL legal moves land on it, one is
 * taken anyway). Equal ranks resolve to the earliest slot in the cyclic
 * order, preserving the plain cyclic behaviour when no mystery cell exists.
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
        MysteryCell mystery = context.board().currentMysteryCell();

        int chosen = -1;
        PlayerAction chosenAction = null;
        int bestRank = Integer.MAX_VALUE;

        for (int k = 0; k < pieces.size(); k++)
        {
            int candidate = (nextIndex + k) % pieces.size();
            Piece piece = pieces.get(candidate);

            PlayerAction action = null;
            int rank = 0;

            if (context.board().positionOf(piece).isPresent())
            {
                byte steps = AbstractPlayerStrategy.adjustedSteps(piece, context.roll());
                if (steps == 0)
                {
                    continue;
                }
                Optional<BoardPosition> destination =
                    AbstractPlayerStrategy.fullLegalDestination(context.board(), piece, steps);
                if (destination.isEmpty())
                {
                    continue;
                }
                action = new AdvancePiece(piece, context.roll());
                if (mystery != null && piece.direction() != null)
                {
                    boolean landsOnMystery = destination.get().equals(mystery.position());
                    if (piece.direction() == Direction.COUNTERCLOCKWISE)
                    {
                        rank = landsOnMystery ? 0 : 1;
                    }
                    else
                    {
                        rank = landsOnMystery ? 1 : 0;
                    }
                }
            }
            else if (context.roll() == DiceConstants.VALUE_TO_LEAVE_BASE
                && !context.board().isAtHome(piece)
                && !AbstractPlayerStrategy.xHoldsOpponentBlockade(piece.colour, context.board()))
            {
                // In base and a six was rolled (and the exit is not blocked): exit.
                // Base exits are unaffected by the mystery-cell preference.
                action = new MoveFrombase(piece);
            }
            else
            {
                continue;
            }

            if (rank < bestRank)
            {
                bestRank = rank;
                chosen = candidate;
                chosenAction = action;
            }
        }

        if (chosenAction == null)
        {
            // Nothing movable this turn: cursor stays where it is.
            return new NoLegalMove();
        }
        nextIndex = (byte) ((chosen + 1) % pieces.size());
        return chosenAction;
    }
}
