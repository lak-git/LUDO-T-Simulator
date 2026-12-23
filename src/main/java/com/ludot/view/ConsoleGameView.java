package com.ludot.view;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.effect.Briefing;
import com.ludot.model.effect.EffectState;
import com.ludot.model.effect.Energized;
import com.ludot.model.effect.Sick;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.BlockadeCapturedEvent;
import com.ludot.view.observer.BlockadeFormedEvent;
import com.ludot.view.observer.BlockadeMovedEvent;
import com.ludot.view.observer.BriefingEarlyReleaseEvent;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.GameEventListener;
import com.ludot.view.observer.HomeGateOpenedEvent;
import com.ludot.view.observer.MysteryCellSpawnedEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceBlockedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceStatus;
import com.ludot.view.observer.PieceTeleportedEvent;
import com.ludot.view.observer.PlayerAnnouncedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundCompletedEvent;
import com.ludot.view.observer.RoundStatusEvent;


/**
 * Players render as {@code [COLOUR]} (uppercase, bracketed)
 * rather than as "the red player", and a per-round
 * {@code end of turn <n>} separator is printed after each round's statuses.
 */
public class ConsoleGameView implements GameEventListener
{
    private final PrintStream out;


    public ConsoleGameView(PrintStream out)
    {
        this.out = out;
    }

    @Override
    public void onEvent(GameEvent event)
    {
        switch (event)
        {
            case PlayerAnnouncedEvent e ->
            {
                String initial = initial(e.colour());
                out.printf(
                    "%s has four (04) pieces named %s1, %s2, %s3, and %s4.%n",
                    playerLabel(e.colour()), initial, initial, initial, initial
                );
            }
            case RollOffRollEvent e ->
            {
                List<String> parts = new ArrayList<>();
                for (int i = 0; i < e.order().size(); i++)
                {
                    parts.add(String.format("%s rolls %d", playerLabel(e.order().get(i)), e.values().get(i)));
                }
                out.println(String.join(" ", parts));
            }
            case RollOffResultEvent e ->
            {
                List<Colour> order = e.rotationOrder();
                out.printf(
                    "%s has the highest roll and will begin the game. "
                    + "The order of a single round is %s, %s, %s, and %s.%n",
                    playerLabel(e.winner()), playerLabel(order.get(0)), playerLabel(order.get(1)),
                    playerLabel(order.get(2)), playerLabel(order.get(3))
                );
            }
            case DiceRolledEvent e ->
                out.printf("%s rolled %d.%n", playerLabel(e.colour()), e.value());
            case PieceMovedToStartEvent e ->
            {
                out.printf(
                    "%s moves piece %s to the starting point.%n",
                    playerLabel(e.colour()), pieceName(e.piece())
                );
                out.printf(
                    "%s now has %d/4 on pieces on the board and %d/4 pieces on the base.%n",
                    playerLabel(e.colour()), e.onBoard(), e.onBase()
                );
            }
            case PieceAdvancedEvent e ->
            {
                boolean oneWay = e.from() instanceof HomeStretch || e.from() instanceof Home;
                if (oneWay)
                {
                    out.printf(
                        "%s moves piece %s from location %s to %s by %d units.%n",
                        playerLabel(e.colour()), pieceName(e.piece()), positionName(e.from()),
                        positionName(e.to()), e.units()
                    );
                }
                else
                {
                    out.printf(
                        "%s moves piece %s from location %s to %s by %d units in %s direction.%n",
                        playerLabel(e.colour()), pieceName(e.piece()), positionName(e.from()),
                        positionName(e.to()), e.units(), directionName(e.direction())
                    );
                }
            }
            case PieceBlockedEvent e ->
            {
                if (e.piece() != null && e.blockingPiece() != null)
                {
                    out.printf(
                        "%s piece %s is blocked from moving from %s to %s by %s piece %s.%n",
                        playerLabel(e.colour()), pieceName(e.piece()), positionName(e.from()),
                        positionName(e.to()), playerLabel(e.blockingPiece().colour), pieceName(e.blockingPiece())
                    );
                    if (e.partialTo() != null)
                    {
                        // T-3 partial move: the same prefix line as the ignore
                        // variant, then the moved-to-square line (flagged: the
                        // assignment template shares the prefix for both variants).
                        out.printf(
                            "%s does not have other pieces in the board to move instead of the blocked piece. "
                            + "Moved the piece to square %s which is the cell before the block.%n",
                            playerLabel(e.colour()), positionName(e.partialTo())
                        );
                    }
                    else
                    {
                        out.printf(
                            "%s does not have other pieces in the board to move instead of the blocked piece. "
                            + "Ignoring the throw and moving on to the next player.%n",
                            playerLabel(e.colour())
                        );
                    }
                }
                else
                {
                    // No specific piece attempted a move (strategy returned NoLegalMove),
                    // or no blocking piece was identified: only the ignore line is printed.
                    out.printf(
                        "%s does not have other pieces in the board to move instead of the blocked piece. "
                        + "Ignoring the throw and moving on to the next player.%n",
                        playerLabel(e.colour())
                    );
                }
            }
            case PieceCapturedEvent e ->
            {
                out.printf(
                    "%s piece %s lands on square %s, captures %s piece %s, and returns it to the base.%n",
                    playerLabel(e.capturerColour()), pieceName(e.capturer()), positionName(e.at()),
                    playerLabel(e.capturedColour()), pieceName(e.captured())
                );
                out.printf(
                    "%s now has %d/4 on pieces on the board and %d/4 pieces on the base.%n",
                    playerLabel(e.capturedColour()), e.capturedOnBoard(), e.capturedOnBase()
                );
            }
            case CoinTossedEvent e ->
                out.printf(
                    "The coin is flipped by %s and the result is %s. "
                    + "Therefore, the piece moves in the %s direction.%n",
                    playerLabel(e.colour()), e.side() == CoinSide.HEADS ? "heads" : "tails",
                    e.side() == CoinSide.HEADS ? "clockwise" : "counterclockwise"
                );
            case BlockadeFormedEvent e ->
                out.printf(
                    "%s forms a block with pieces %s at location %s.%n",
                    playerLabel(e.colour()), pieceList(e.blockade().occupants()), positionName(e.at())
                );
            case BlockadeMovedEvent e ->
            {
                out.printf(
                    "%s moves the block from location %s to %s by %d units in %s direction.%n",
                    playerLabel(e.colour()), positionName(e.from()), positionName(e.to()),
                    e.units(), directionName(e.direction())
                );
                for (Piece occupant : e.blockade().occupants())
                {
                    out.printf(
                        "%s moves piece %s from location %s to %s by %d units in %s direction.%n",
                        playerLabel(e.colour()), pieceName(occupant), positionName(e.from()),
                        positionName(e.to()), e.units(), directionName(e.direction())
                    );
                }
            }
            case BlockadeCapturedEvent e ->
            {
                out.printf(
                    "%s's block captures the %s's block at location %s " + "and returns it to the base.%n",
                    playerLabel(e.capturerColour()), playerLabel(e.capturedColour()), positionName(e.at())
                );
                out.printf(
                    "%s now has %d/4 on pieces on the board and %d/4 pieces on the base.%n",
                    playerLabel(e.capturedColour()), e.capturedOnBoard(), e.capturedOnBase()
                );
            }
            case BlockadeBrokenEvent e ->
            {
                out.printf(
                    "%s's block at location %s is broken%s.%n",
                    playerLabel(e.colour()), positionName(e.at()), e.byForce() ? " by force" : ""
                );
                // The leavers' movement lines are printed by the per-leaver
                // PieceAdvancedEvents the engine publishes right after this event.
                out.printf(
                    "Piece %s remains at location %s.%n",
                    pieceName(e.stayer()), positionName(e.at())
                );
            }
            case HomeGateOpenedEvent e ->
                out.printf(
                    "The home gate opens for %s: no opponent pieces remain to capture.%n",
                    playerLabel(e.colour())
                );
            case MysteryCellSpawnedEvent e ->
                out.printf(
                    "A mystery cell has spawned in location %s and will be at this location "
                    + "for the next four rounds.%n",
                    positionName(e.location())
                );
            case PieceTeleportedEvent e -> printTeleport(e);
            case BriefingEarlyReleaseEvent e ->
                out.printf(
                    "%s piece %s is movement-restricted and has rolled three consecutively. "
                    + "Teleporting piece %s to base.%n",
                    playerLabel(e.colour()), pieceName(e.piece()), pieceName(e.piece())
                );
            case RoundStatusEvent e ->
            {
                // One event per player: the colour is carried by the statuses themselves.
                Colour colour = e.statuses().isEmpty() ? Colour.RED : e.statuses().get(0).colour();
                out.printf(
                    "============================ Location of pieces %s ============================%n",
                    playerLabel(colour)
                );
                for (PieceStatus status : e.statuses())
                {
                    out.printf("Piece %s -> %s.%n", pieceName(status.piece()), positionName(status.location()));
                }
                if (e.mysteryCell().isPresent())
                {
                    out.printf(
                        "The mystery cell is at %s and will be at that location for the next %d values.%n",
                        positionName(e.mysteryCell().get().position()), e.mysteryCell().get().roundsRemaining()
                    );
                }
            }
            case RoundCompletedEvent e ->
                out.printf(
                    "============================ end of turn %d ============================%n",
                    e.roundNumber()
                );
            case PlayerWonEvent e ->
                out.printf("%s wins!!!%n", playerLabel(e.colour()));
        }
    }

    private String playerLabel(Colour colour)
    {
        return "[" + colour.name() + "]";
    }

    private String locationColour(Colour colour)
    {
        return colour.name().toLowerCase();
    }

    private String initial(Colour colour)
    {
        return colour.name().substring(0, 1);
    }

    private String pieceName(Piece piece)
    {
        return initial(piece.colour) + piece.index;
    }

    private String pieceList(List<Piece> pieces)
    {
        List<String> names = new ArrayList<>();
        for (Piece piece : pieces)
        {
            names.add(pieceName(piece));
        }
        if (names.size() == 1)
        {
            return names.get(0);
        }
        return String.join(
            ", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1
        );
    }

    private void printTeleport(PieceTeleportedEvent event)
    {
        TeleportOutcome teleport = event.teleport();
        String location = teleport.triggeredReset() || teleport.finalPosition().isEmpty()
            ? "Base" : positionName(teleport.finalPosition().get());
        out.printf(
            "%s lands on a mystery cell and is teleported to %s.%n",
            playerLabel(event.colour()), location
        );
        for (int i = 0; i < teleport.targets().size(); i++)
        {
            Teleportation target = teleport.targets().get(i);
            out.printf(
                "%s piece %s teleported to %s.%n",
                playerLabel(event.colour()), pieceName(event.piece()), targetName(target)
            );
            // [GAMMA, BETA]: the Beta hop prints the special line instead.
            if (target == Teleportation.GAMMA
                && i + 1 < teleport.targets().size()
                && teleport.targets().get(i + 1) == Teleportation.BETA)
            {
                out.printf(
                    "The %s piece %s is moving in a counterclockwise direction. "
                    + "Teleporting to Beta from Gamma.%n",
                    playerLabel(event.colour()), pieceName(event.piece())
                );
                i++;
            }
        }
        if (teleport.statusApplied().isPresent())
        {
            EffectState effect = teleport.statusApplied().get();
            if (effect instanceof Energized)
            {
                out.printf(
                    "%s piece %s feels energized, and movement speed doubles.%n",
                    playerLabel(event.colour()), pieceName(event.piece())
                );
            }
            else if (effect instanceof Sick)
            {
                out.printf(
                    "%s piece %s feels sick, and movement speed halves.%n",
                    playerLabel(event.colour()), pieceName(event.piece())
                );
            }
            else if (effect instanceof Briefing)
            {
                out.printf(
                    "%s piece %s attends briefing and cannot move for four rounds.%n",
                    playerLabel(event.colour()), pieceName(event.piece())
                );
            }
        }
        if (teleport.directionFlipped())
        {
            out.printf(
                "The %s piece %s, which was moving clockwise, "
                + "has changed to moving counterclockwise.%n",
                playerLabel(event.colour()), pieceName(event.piece())
            );
        }
    }

    private String positionName(BoardPosition position)
    {
        return switch (position)
        {
            case StandardPath p -> String.valueOf(p.cellIndex());
            case HomeStretch hs -> locationColour(hs.colour()) + "homepath" + hs.offset();
            case Base b -> "Base";
            case Home h -> "Home";
        };
    }

    private String directionName(Direction direction)
    {
        return direction.name().toLowerCase();
    }

    /** Alpha, Beta, Gamma, Base, Approach, X — the T-11 teleport target display names. */
    private String targetName(Teleportation target)
    {
        if (target == Teleportation.X)
        {
            return "X";
        }
        String name = target.name();
        return name.charAt(0) + name.substring(1).toLowerCase();
    }
}
