package com.ludot.model.player.strategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.BlockadeConstants;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.rule.PriorityRule;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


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
     * M3 fallback: full legal moves first, then partials, then a base exit on a
     * six; blockade members are breaking-move candidates (T-5, full roll,
     * original direction) AFTER non-blockade pieces. NoLegalMove if nothing.
     */
    protected PlayerAction fallbackMove(TurnContext context)
    {
        ROBoard board = context.board();
        List<Piece> singles = new ArrayList<>();
        List<Piece> members = new ArrayList<>();
        for (Piece piece : context.player().pieces())
        {
            if (isBlockadeMember(piece, board))
            {
                members.add(piece);
            }
            else
            {
                singles.add(piece);
            }
        }

        for (Piece piece : singles)
        {
            byte steps = adjustedSteps(piece, context.roll());
            if (steps == 0)
            {
                continue;
            }
            if (fullLegalDestination(board, piece, steps).isPresent())
            {
                return new AdvancePiece(piece, context.roll());
            }
        }
        for (Piece piece : singles)
        {
            byte steps = adjustedSteps(piece, context.roll());
            if (steps == 0)
            {
                continue;
            }
            if (partialDestination(board, piece, steps).isPresent())
            {
                return new AdvancePiece(piece, context.roll());
            }
        }
        for (Piece piece : members)
        {
            byte steps = adjustedSteps(piece, context.roll());
            if (steps == 0)
            {
                continue;
            }
            if (fullLegalDestination(board, piece, steps).isPresent())
            {
                return new AdvancePiece(piece, context.roll());
            }
        }
        for (Piece piece : members)
        {
            byte steps = adjustedSteps(piece, context.roll());
            if (steps == 0)
            {
                continue;
            }
            if (partialDestination(board, piece, steps).isPresent())
            {
                return new AdvancePiece(piece, context.roll());
            }
        }

        if (context.roll() == DiceConstants.VALUE_TO_LEAVE_BASE
            && !xHoldsOpponentBlockade(context.player().colour(), board))
        {
            for (Piece piece : context.player().pieces())
            {
                if (board.positionOf(piece).isEmpty() && !board.isAtHome(piece))
                {
                    return new MoveFrombase(piece);
                }
            }
        }
        return new NoLegalMove();
    }

    // ------------------------------------------------- shared movement helpers

    /**
     * M4: the piece's effect-adjusted roll for movement prediction; zero when
     * the piece cannot move this turn (Briefing-restricted, or a sick roll
     * halving to zero). adjustRoll is pure, so predicting is safe.
     */
    public static byte adjustedSteps(Piece piece, byte roll)
    {
        if (!piece.state().canMove())
        {
            return 0;
        }
        return piece.state().adjustRoll(roll);
    }

    /** True when the piece sits inside a blockade (its positionOf cell holds one). */
    public static boolean isBlockadeMember(Piece piece, ROBoard board)
    {
        Optional<BoardPosition> position = board.positionOf(piece);
        if (position.isEmpty())
        {
            return false;
        }
        Optional<Movable> occupant = board.occupantAt(position.get());
        return occupant.isPresent() && occupant.get() instanceof Blockade blockade && blockade.contains(piece);
    }

    /**
     * Direction-aware geometry + T-7 gate: the cell the piece would actually
     * reach after {@code steps} cells, with ring continuation when the gate
     * rejects stretch entry. Ignores occupancy.
     */
    public static Optional<BoardPosition> resolvedGeometry(ROBoard board, Piece piece, byte steps)
    {
        Optional<BoardPosition> from = board.positionOf(piece);
        if (from.isEmpty() || piece.direction() == null)
        {
            return Optional.empty();
        }
        Optional<BoardPosition> destination =
            board.destinationAfter(from.get(), steps, piece.direction(), piece.colour);
        if (destination.isEmpty())
        {
            return Optional.empty();
        }
        if (destination.get() instanceof HomeStretch || destination.get() instanceof Home)
        {
            // T-7 gate prediction: only a capture admits stretch entry here.
            // The open home gate (turn-service buffer) is unknown to the
            // strategy, so the prediction assumes the gate is CLOSED — the
            // validator resolves the real landing at execution time.
            boolean enterOk = piece.hasCaptured()
                && (piece.direction() == Direction.CLOCKWISE || piece.approachPassCount() >= 1);
            // The gate only guards the ring->stretch transition; stretch moves are one-way.
            if (!enterOk && from.get() instanceof StandardPath)
            {
                return Optional.of(ringContinuation(from.get(), steps, piece.direction()));
            }
        }
        return destination;
    }

    /**
     * Full legal advance: geometry + gate + no opponent blockade on the path and
     * no opponent blockade at the landing cell (own pieces/blockades form/join,
     * an opponent single piece is captured — all legal).
     */
    public static Optional<BoardPosition> fullLegalDestination(ROBoard board, Piece piece, byte steps)
    {
        Optional<BoardPosition> from = board.positionOf(piece);
        if (from.isEmpty())
        {
            return Optional.empty();
        }
        Optional<BoardPosition> resolved = resolvedGeometry(board, piece, steps);
        if (resolved.isEmpty())
        {
            return Optional.empty();
        }
        if (opponentBlockadeBlocksPath(board, piece, from.get(), steps))
        {
            return Optional.empty();
        }
        Optional<Movable> occupant = board.occupantAt(resolved.get());
        if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
            && blockade.occupants().get(0).colour != piece.colour)
        {
            return Optional.empty();
        }
        return resolved;
    }

    /**
     * Partial advance (T-3): the adjacent cell before the first opponent blockade
     * on the path, or before the landing cell when the roll would carry past it.
     */
    public static Optional<BoardPosition> partialDestination(ROBoard board, Piece piece, byte steps)
    {
        Optional<BoardPosition> from = board.positionOf(piece);
        if (from.isEmpty() || piece.direction() == null)
        {
            return Optional.empty();
        }
        Optional<BoardPosition> geometric =
            board.destinationAfter(from.get(), steps, piece.direction(), piece.colour);
        if (geometric.isEmpty())
        {
            return Optional.empty();
        }

        // Intermediate cells strictly between from and the destination.
        if (from.get() instanceof StandardPath path)
        {
            int i = path.cellIndex();
            BoardPosition previous = from.get();
            for (int k = 1; k < steps; k++)
            {
                BoardPosition cellK = new StandardPath((byte) safeMod(
                    piece.direction() == Direction.CLOCKWISE ? i + k : i - k));
                Optional<Movable> occupant = board.occupantAt(cellK);
                if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
                    && blockade.occupants().get(0).colour != piece.colour)
                {
                    // A blockade in the adjacent cell leaves no room to move: no partial.
                    if (k == 1)
                    {
                        return Optional.empty();
                    }
                    return Optional.of(previous);
                }
                previous = cellK;
            }
        }
        return Optional.empty();
    }

    /** True when an opponent blockade sits strictly between from and the destination. */
    private static boolean opponentBlockadeBlocksPath(ROBoard board, Piece piece, BoardPosition from, byte steps)
    {
        if (!(from instanceof StandardPath path) || piece.direction() == null)
        {
            return false;
        }
        int i = path.cellIndex();
        for (int k = 1; k < steps; k++)
        {
            BoardPosition cellK = new StandardPath((byte) safeMod(
                piece.direction() == Direction.CLOCKWISE ? i + k : i - k));
            Optional<Movable> occupant = board.occupantAt(cellK);
            if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
                && blockade.occupants().get(0).colour != piece.colour)
            {
                return true;
            }
        }
        return false;
    }

    /** True when the player's own X cell holds an opponent blockade (exit invalid). */
    public static boolean xHoldsOpponentBlockade(Colour colour, ROBoard board)
    {
        Optional<Movable> occupant = board.occupantAt(board.xCellFor(colour));
        return occupant.isPresent() && occupant.get() instanceof Blockade blockade
            && blockade.occupants().get(0).colour != colour;
    }

    /** The cell reached by {@code steps} cells if the home stretch did not exist. */
    public static BoardPosition ringContinuation(BoardPosition from, int steps, Direction direction)
    {
        int i = ((StandardPath) from).cellIndex();
        return new StandardPath((byte) safeMod(direction == Direction.CLOCKWISE ? i + steps : i - steps));
    }

    /**
     * Direction-aware remaining distance to the piece's own home:
     * CW -> (approach - i) mod 52 + 6; CCW -> (i - approach) mod 52 + 6;
     * stretch -> 5 - offset + 1.
     */
    public static int remainingDistanceToHome(Piece piece, ROBoard board)
    {
        Optional<BoardPosition> position = board.positionOf(piece);
        if (position.isEmpty())
        {
            return Integer.MAX_VALUE;
        }
        if (position.get() instanceof HomeStretch stretch)
        {
            return BoardConstants.HOME_STRETCH_LENGTH - stretch.offset() + 1;
        }
        if (position.get() instanceof StandardPath path)
        {
            int i = path.cellIndex();
            int approach = ((StandardPath) board.approachCellFor(piece.colour)).cellIndex();
            int distance = piece.direction() == Direction.CLOCKWISE
                ? safeMod(approach - i) : safeMod(i - approach);
            return distance + BoardConstants.HOME_STRETCH_LENGTH + 1;
        }
        return Integer.MAX_VALUE;
    }

    /** Pieces of the player that are NOT inside a blockade, in index order. */
    public static List<Piece> nonBlockadedPieces(Player player, ROBoard board)
    {
        List<Piece> singles = new ArrayList<>();
        for (Piece piece : player.pieces())
        {
            if (!isBlockadeMember(piece, board))
            {
                singles.add(piece);
            }
        }
        return singles;
    }

    /**
     * T-4 direction: the direction of the member with the longest remaining
     * geometric distance to home; tie -> CLOCKWISE.
     */
    public static Direction blockadeDirection(Blockade blockade, ROBoard board)
    {
        Colour colour = blockade.occupants().get(0).colour;
        Optional<BoardPosition> position = board.positionOf(blockade.occupants().get(0));
        if (position.isEmpty() || !(position.get() instanceof StandardPath path))
        {
            return Direction.CLOCKWISE;
        }
        int i = path.cellIndex();
        int approach = ((StandardPath) board.approachCellFor(colour)).cellIndex();
        int clockwiseDistance = safeMod(approach - i) + BoardConstants.HOME_STRETCH_LENGTH + 1;
        int counterDistance = safeMod(i - approach) + BoardConstants.HOME_STRETCH_LENGTH + 1;
        return clockwiseDistance >= counterDistance ? Direction.CLOCKWISE : Direction.COUNTERCLOCKWISE;
    }

    /**
     * Full legal T-4 blockade move destination: steps = roll / size must be > 0,
     * the path must be clear of opponent blockades, and the landing must be
     * legal (own pieces merge, an opponent single or equal-size blockade is
     * captured). Empty when the move is impossible or blocked.
     */
    public static Optional<BoardPosition> blockadeMoveDestination(ROBoard board, Blockade blockade, byte roll)
    {
        if (blockade.size() < BlockadeConstants.MIN_BLOCKADE_SIZE)
        {
            return Optional.empty();
        }
        byte steps = (byte) (roll / blockade.size());
        if (steps == 0)
        {
            return Optional.empty();
        }
        Optional<BoardPosition> from = board.positionOf(blockade.occupants().get(0));
        if (from.isEmpty())
        {
            return Optional.empty();
        }
        Colour colour = blockade.occupants().get(0).colour;
        Direction direction = blockadeDirection(blockade, board);
        Optional<BoardPosition> destination = board.destinationAfter(from.get(), steps, direction, colour);
        if (destination.isEmpty())
        {
            return Optional.empty();
        }
        BoardPosition resolved = destination.get();
        if ((resolved instanceof HomeStretch || resolved instanceof Home) && from.get() instanceof StandardPath)
        {
            // T-7 gate prediction: every participant must have captured. The
            // open home gate is unknown here, so the gate is assumed CLOSED
            // (the validator resolves the real landing at execution time).
            boolean allCaptured = blockade.occupants().stream().allMatch(Piece::hasCaptured);
            if (!allCaptured)
            {
                resolved = ringContinuation(from.get(), steps, direction);
            }
        }
        if (from.get() instanceof StandardPath path)
        {
            int i = path.cellIndex();
            for (int k = 1; k < steps; k++)
            {
                BoardPosition cellK = new StandardPath((byte) safeMod(
                    direction == Direction.CLOCKWISE ? i + k : i - k));
                Optional<Movable> occupant = board.occupantAt(cellK);
                if (occupant.isPresent() && occupant.get() instanceof Blockade b
                    && b.occupants().get(0).colour != colour)
                {
                    return Optional.empty();
                }
            }
        }
        Optional<Movable> occupant = board.occupantAt(resolved);
        if (occupant.isPresent() && occupant.get() instanceof Blockade b)
        {
            if (b.occupants().get(0).colour == colour)
            {
                return Optional.of(resolved);
            }
            // Opponent blockade: legal only for equal sizes (T-8).
            return b.size() == blockade.size() ? Optional.of(resolved) : Optional.empty();
        }
        return Optional.of(resolved);
    }

    private static int safeMod(int x)
    {
        return ((x % BoardConstants.STANDARD_PATH_LENGTH) + BoardConstants.STANDARD_PATH_LENGTH)
            % BoardConstants.STANDARD_PATH_LENGTH;
    }
}
