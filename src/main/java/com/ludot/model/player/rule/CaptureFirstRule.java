package com.ludot.model.player.rule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


/**
 * Capture an opponent piece by landing on it. Red: onlyNeedy=false (any own
 * piece may capture; target = the opponent piece closest to ITS OWN home per
 * the M2 metric). Yellow: onlyNeedy=true (only pieces with captureCount==0 may
 * capture). Only single-piece moves are considered (never whole blockades).
 * Tie-breaks: lower capturer piece index, then lower target index.
 */
public class CaptureFirstRule implements PriorityRule
{
    private final boolean onlyNeedy;


    public CaptureFirstRule()
    {
        this(false);
    }

    public CaptureFirstRule(boolean onlyNeedy)
    {
        this.onlyNeedy = onlyNeedy;
    }

    private record CaptureCandidate(Piece capturer, Piece target, BoardPosition targetPosition) {}

    @Override
    public boolean isApplicable(TurnContext context)
    {
        return !captureCandidates(context).isEmpty();
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        Comparator<CaptureCandidate> comparator =
            Comparator.<CaptureCandidate>comparingInt(candidate -> targetDistanceToOwnHome(candidate, context.board()))
                .thenComparingInt(candidate -> candidate.capturer().index)
                .thenComparingInt(candidate -> candidate.target().index);

        CaptureCandidate best = captureCandidates(context).stream().min(comparator).orElseThrow();
        return new AdvancePiece(best.capturer(), context.roll());
    }

    private List<CaptureCandidate> captureCandidates(TurnContext context)
    {
        List<CaptureCandidate> captureCandidates = new ArrayList<>();
        for (Piece piece : context.player().pieces())
        {
            if (AbstractPlayerStrategy.isBlockadeMember(piece, context.board()))
            {
                continue;
            }
            if (onlyNeedy && piece.captureCount() > 0)
            {
                continue;
            }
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
            Optional<Movable> occupant = context.board().occupantAt(destination.get());
            if (occupant.isPresent() && occupant.get() instanceof Piece target && target.colour != piece.colour)
            {
                captureCandidates.add(new CaptureCandidate(piece, target, destination.get()));
            }
        }
        return captureCandidates;
    }

    /**
     * Remaining distance from the target's position to the target's own home
     * (M2 metric): StandardPath(i) -> (approach - i) mod 52 + 6;
     * HomeStretch(c, o) -> 5 - o.
     *
     * NOTE: unlike {@link AbstractPlayerStrategy#remainingDistanceToHome} — the
     * mover's own direction-aware distance — this is the TARGET piece's M2
     * metric (always toward the target's own home, ignoring its direction).
     */
    private int targetDistanceToOwnHome(CaptureCandidate candidate, ROBoard board)
    {
        BoardPosition position = candidate.targetPosition();
        if (position instanceof StandardPath path)
        {
            int approach = ((StandardPath) board.approachCellFor(candidate.target().colour)).cellIndex();
            int toApproach = (approach - path.cellIndex() + BoardConstants.STANDARD_PATH_LENGTH)
                % BoardConstants.STANDARD_PATH_LENGTH;
            return toApproach + BoardConstants.HOME_STRETCH_LENGTH + 1;
        }
        if (position instanceof HomeStretch stretch)
        {
            return BoardConstants.HOME_STRETCH_LENGTH - stretch.offset();
        }
        return 0;
    }
}
