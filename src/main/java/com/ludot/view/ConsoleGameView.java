package com.ludot.view;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.BlockadeCapturedEvent;
import com.ludot.view.observer.BlockadeFormedEvent;
import com.ludot.view.observer.BlockadeMovedEvent;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEvent;
import com.ludot.view.observer.GameEventListener;
import com.ludot.view.observer.HomeGateOpenedEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceBlockedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceStatus;
import com.ludot.view.observer.PlayerAnnouncedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundStatusEvent;


/**
 * The only class producing the exact Section-3.1 message strings; dispatches via
 * an exhaustive pattern-matching switch over the sealed GameEvent hierarchy.
 * The coin/blockade templates were invented in the Section-3.1 style (flagged
 * in the report): the assignment defines none.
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
                String name = colourName(e.colour());
                String initial = initial(e.colour());
                out.printf("The %s player has four (04) pieces named %s1, %s2, %s3, and %s4.%n",
                    name, initial, initial, initial, initial);
            }
            case RollOffRollEvent e ->
            {
                List<String> parts = new ArrayList<>();
                for (int i = 0; i < e.order().size(); i++)
                {
                    parts.add(String.format("%s rolls %d", colourName(e.order().get(i)), e.values().get(i)));
                }
                out.println(String.join(" ", parts));
            }
            case RollOffResultEvent e ->
            {
                List<Colour> order = e.rotationOrder();
                out.printf("%s player has the highest roll and will begin the game. "
                        + "The order of a single round is %s, %s, %s, and %s.%n",
                    colourName(e.winner()), colourName(order.get(0)), colourName(order.get(1)),
                    colourName(order.get(2)), colourName(order.get(3)));
            }
            case DiceRolledEvent e ->
                out.printf("%s player rolled %d.%n", colourName(e.colour()), e.value());
            case PieceMovedToStartEvent e ->
            {
                out.printf("%s player moves piece %s to the starting point.%n",
                    colourName(e.colour()), pieceName(e.piece()));
                out.printf("%s player now has %d/4 on pieces on the board and %d/4 pieces on the base.%n",
                    colourName(e.colour()), e.onBoard(), e.onBase());
            }
            case PieceAdvancedEvent e ->
            {
                // FLAG: the assignment template omits the piece name; we include it as the obvious intent.
                // A move FROM the home stretch (or home) is one-way: the piece's
                // stored ring direction is stale there, so the clause is omitted.
                boolean oneWay = e.from() instanceof HomeStretch || e.from() instanceof Home;
                if (oneWay)
                {
                    out.printf("%s moves piece %s from location %s to %s by %d units.%n",
                        colourName(e.colour()), pieceName(e.piece()), positionText(e.from()),
                        positionText(e.to()), e.units());
                }
                else
                {
                    out.printf("%s moves piece %s from location %s to %s by %d units in %s direction.%n",
                        colourName(e.colour()), pieceName(e.piece()), positionText(e.from()),
                        positionText(e.to()), e.units(), directionName(e.direction()));
                }
            }
            case PieceBlockedEvent e ->
            {
                if (e.piece() != null && e.blockingPiece() != null)
                {
                    out.printf("%s piece %s is blocked from moving from %s to %s by %s piece %s.%n",
                        colourName(e.colour()), pieceName(e.piece()), positionText(e.from()),
                        positionText(e.to()), colourName(e.blockingPiece().colour), pieceName(e.blockingPiece()));
                    if (e.partialTo() != null)
                    {
                        // T-3 partial move: the same prefix line as the ignore
                        // variant, then the moved-to-square line (flagged: the
                        // assignment template shares the prefix for both variants).
                        out.printf("%s does not have other pieces in the board to move instead of the blocked piece. "
                                + "Moved the piece to square %s which is the cell before the block.%n",
                            colourName(e.colour()), positionText(e.partialTo()));
                    }
                    else
                    {
                        out.printf("%s does not have other pieces in the board to move instead of the blocked piece. "
                                + "Ignoring the throw and moving on to the next player.%n",
                            colourName(e.colour()));
                    }
                }
                else
                {
                    // No specific piece attempted a move (strategy returned NoLegalMove),
                    // or no blocking piece was identified: only the ignore line is printed.
                    out.printf("%s does not have other pieces in the board to move instead of the blocked piece. "
                            + "Ignoring the throw and moving on to the next player.%n",
                        colourName(e.colour()));
                }
            }
            case PieceCapturedEvent e ->
            {
                out.printf("%s piece %s lands on square %s, captures %s piece %s, and returns it to the base.%n",
                    colourName(e.capturerColour()), pieceName(e.capturer()), positionText(e.at()),
                    colourName(e.capturedColour()), pieceName(e.captured()));
                out.printf("%s player now has %d/4 on pieces on the board and %d/4 pieces on the base.%n",
                    colourName(e.capturedColour()), e.capturedOnBoard(), e.capturedOnBase());
            }
            case CoinTossedEvent e ->
                out.printf("The coin is flipped by the %s player and the result is %s. "
                        + "Therefore, the piece moves in the %s direction.%n",
                    colourName(e.colour()), e.side() == CoinSide.HEADS ? "heads" : "tails",
                    e.side() == CoinSide.HEADS ? "clockwise" : "counterclockwise");
            case BlockadeFormedEvent e ->
                out.printf("The %s player forms a block with pieces %s at location %s.%n",
                    colourName(e.colour()), pieceList(e.blockade().occupants()), positionText(e.at()));
            case BlockadeMovedEvent e ->
            {
                out.printf("%s player moves the block from location %s to %s by %d units in %s direction.%n",
                    colourName(e.colour()), positionText(e.from()), positionText(e.to()),
                    e.units(), directionName(e.direction()));
                for (Piece occupant : e.blockade().occupants())
                {
                    out.printf("%s moves piece %s from location %s to %s by %d units in %s direction.%n",
                        colourName(e.colour()), pieceName(occupant), positionText(e.from()),
                        positionText(e.to()), e.units(), directionName(e.direction()));
                }
            }
            case BlockadeCapturedEvent e ->
            {
                out.printf("%s player's block captures the %s player's block at location %s "
                        + "and returns it to the base.%n",
                    colourName(e.capturerColour()), colourName(e.capturedColour()), positionText(e.at()));
                out.printf("%s player now has %d/4 on pieces on the board and %d/4 pieces on the base.%n",
                    colourName(e.capturedColour()), e.capturedOnBoard(), e.capturedOnBase());
            }
            case BlockadeBrokenEvent e ->
            {
                out.printf("%s player's block at location %s is broken%s.%n",
                    colourName(e.colour()), positionText(e.at()), e.byForce() ? " by force" : "");
                // The leavers' movement lines are printed by the per-leaver
                // PieceAdvancedEvents the engine publishes right after this event.
                out.printf("Piece %s remains at location %s.%n",
                    pieceName(e.stayer()), positionText(e.at()));
            }
            case HomeGateOpenedEvent e ->
                out.printf("The home gate opens for the %s player: no opponent pieces remain to capture.%n",
                    colourName(e.colour()));
            case RoundStatusEvent e ->
            {
                // One event per player: the colour is carried by the statuses themselves.
                Colour colour = e.statuses().isEmpty() ? Colour.RED : e.statuses().get(0).colour();
                out.printf("============================ Location of pieces %s ============================%n",
                    colourName(colour));
                for (PieceStatus status : e.statuses())
                {
                    out.printf("Piece %s -> %s.%n", pieceName(status.piece()), positionText(status.location()));
                }
            }
            case PlayerWonEvent e ->
                out.printf("%s player wins!!!%n", colourName(e.colour()));
        }
    }

    private String colourName(Colour colour)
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
        return String.join(", ", names.subList(0, names.size() - 1))
            + " and " + names.get(names.size() - 1);
    }

    private String positionText(BoardPosition position)
    {
        return switch (position)
        {
            case StandardPath p -> String.valueOf(p.cellIndex());
            case HomeStretch hs -> colourName(hs.colour()) + "homepath" + hs.offset();
            case Base b -> "Base";
            case Home h -> "Home";
        };
    }

    private String directionName(Direction direction)
    {
        return direction.name().toLowerCase();
    }
}
