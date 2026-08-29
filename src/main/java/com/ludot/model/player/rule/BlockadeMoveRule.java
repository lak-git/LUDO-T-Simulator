package com.ludot.model.player.rule;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.AbstractPlayerStrategy;
import com.ludot.model.position.BoardPosition;


/**
 * Green's T-4 rule: move a whole blockade when steps = roll / size > 0 and the
 * move is fully legal (path + landing). Among the player's blockades the
 * OLDEST (smallest formationSequence) is moved first.
 */
public class BlockadeMoveRule implements PriorityRule
{
    @Override
    public boolean isApplicable(TurnContext context)
    {
        return bestBlockade(context).isPresent();
    }

    @Override
    public PlayerAction apply(TurnContext context)
    {
        Blockade blockade = bestBlockade(context).orElseThrow();
        return new MoveBlockade(blockade, context.roll());
    }

    private Optional<Blockade> bestBlockade(TurnContext context)
    {
        Blockade best = null;
        for (Blockade blockade : ownBlockades(context))
        {
            // M4: a blockade with any movement-restricted occupant cannot move.
            // Blockade moves are never roll-adjusted by effects.
            if (blockade.occupants().stream().anyMatch(p -> !p.state().canMove()))
            {
                continue;
            }
            if (AbstractPlayerStrategy.blockadeMoveDestination(context.board(), blockade, context.roll())
                .isPresent())
            {
                if (best == null || blockade.formationSequence() < best.formationSequence())
                {
                    best = blockade;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** All distinct own blockades on the board, derived from the player's pieces. */
    private Set<Blockade> ownBlockades(TurnContext context)
    {
        Set<Blockade> blockades = new HashSet<>();
        for (Piece piece : context.player().pieces())
        {
            Optional<BoardPosition> position = context.board().positionOf(piece);
            if (position.isEmpty())
            {
                continue;
            }
            Optional<Movable> occupant = context.board().occupantAt(position.get());
            if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
                && blockade.occupants().get(0).colour == piece.colour)
            {
                blockades.add(blockade);
            }
        }
        return blockades;
    }
}
