package com.ludot.model.player.rule;

import java.util.Optional;
import com.ludot.config.constant.DiceConstants;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;
import com.ludot.model.position.BoardPosition;


/**
 * Red: keep one piece on the standard path — exit base only when a six is
 * rolled, the base is non-empty, a piece is on the board, and NO own piece can
 * capture an opponent by moving exactly six cells (CaptureFirstRule would have
 * caught it). Skipped when the X cell holds an opponent blockade.
 */
public class SinglePieceOnBoardRule implements PriorityRule
{
    @Override
    public boolean isApplicable(TurnContext context)
    {
        if (context.roll() != DiceConstants.VALUE_TO_LEAVE_BASE
            || basePiece(context).isEmpty()
            || onBoardPieceCount(context) == 0
            || AbstractPlayerStrategy.xHoldsOpponentBlockade(context.player().colour(), context.board()))
        {
            return false;
        }
        return !canCaptureByExactlySix(context);
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        return new MoveFromBase(basePiece(context).orElseThrow());
    }

    private boolean canCaptureByExactlySix(TurnContext context)
    {
        for (Piece piece : context.player().pieces())
        {
            byte steps = AbstractPlayerStrategy.adjustedSteps(piece, DiceConstants.VALUE_TO_LEAVE_BASE);
            if (steps == 0)
            {
                continue;
            }
            Optional<BoardPosition> destination = AbstractPlayerStrategy.fullLegalDestination(
                context.board(), piece, steps);
            if (destination.isEmpty())
            {
                continue;
            }
            Optional<Movable> occupant = context.board().occupantAt(destination.get());
            if (occupant.isPresent() && occupant.get() instanceof Piece target && target.colour != piece.colour)
            {
                return true;
            }
        }
        return false;
    }

    private int onBoardPieceCount(TurnContext context)
    {
        int count = 0;
        for (Piece piece : context.player().pieces())
        {
            if (context.board().positionOf(piece).isPresent())
            {
                count++;
            }
        }
        return count;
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
