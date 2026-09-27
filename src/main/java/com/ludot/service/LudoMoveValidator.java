package com.ludot.service;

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
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


/**
 * Validates player actions and resolves where pieces land and what they capture or join.
 * For every legal action it resolves exactly where the
 * piece lands (stretch entry gate, ring continuation, partial target) and what
 * it captures or joins; the executor consumes this resolution unchanged.
 */
public class LudoMoveValidator implements MoveValidator
{
    @Override
    public ValidationResult validateMove(PlayerAction action, ROBoard board, byte roll, boolean homeGateOpen)
    {
        return switch (action)
        {
            case MoveFromBase move -> validateExit(move, board, roll);
            case AdvancePiece advance -> validateAdvance(advance, board, roll, homeGateOpen);
            case MoveBlockade moveBlockade -> validateBlockadeMove(moveBlockade, board, roll, homeGateOpen);
            case NoLegalMove none -> ValidationResult.noLegalMove();
        };
    }

    // ---------------------------------------------------------------- base exit

    private ValidationResult validateExit(MoveFromBase move, ROBoard board, byte roll)
    {
        Piece piece = move.piece();
        BoardPosition xCell = board.xCellFor(piece.colour);
        if (roll != DiceConstants.VALUE_TO_LEAVE_BASE)
        {
            // Rule 4: exiting the base requires a six.
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }

        Optional<Movable> occupant = board.occupantAt(xCell);
        if (occupant.isEmpty())
        {
            return ValidationResult.resolved(
                xCell, Optional.empty(), Optional.empty(), false
            );
        }
        Movable onX = occupant.get();
        if (onX instanceof Piece other && other.colour == piece.colour)
        {
            // Own single piece on X: block formation (legal).
            return ValidationResult.resolved(
                xCell, Optional.empty(), Optional.empty(), false
            );
        }
        if (onX instanceof Blockade ownBlockade && ownBlockade.occupants().get(0).colour == piece.colour)
        {
            // Own blockade on X: join it (legal).
            return ValidationResult.resolved(
                xCell, Optional.empty(), Optional.of(ownBlockade), false
            );
        }
        if (onX instanceof Piece opponent)
        {
            // Opponent single piece on X: capture it (legal).
            return ValidationResult.resolved(
                xCell, Optional.of(opponent), Optional.empty(), false
            );
        }
        // Opponent blockade on X: invalid, no partial is possible.
        Blockade opponentBlockade = (Blockade) onX;
        return ValidationResult.rejected(Optional.of(opponentBlockade.occupants().get(0)), Optional.empty());
    }

    // --------------------------------------------------------------- single piece

    private ValidationResult validateAdvance(
        AdvancePiece advance, ROBoard board, byte roll, boolean homeGateOpen
    )
    {
        Piece piece = advance.piece();
        // M4: an effect that forbids movement (Briefing) makes any advance invalid.
        if (!piece.state().canMove())
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        // M4: the state effect adjusts the roll (sick halves, energized doubles);
        // an adjusted value of zero means the piece cannot move this turn.
        byte effective = piece.state().adjustRoll(roll);
        if (effective == 0)
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        Optional<BoardPosition> from = board.positionOf(piece);
        if (from.isEmpty())
        {
            // Not on the board (still in base or already home): cannot advance.
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        return resolveAdvance(piece, from.get(), effective, board, homeGateOpen);
    }

    /**
     * Shared resolution logic for one piece moving {@code roll} cells from {@code from}.
     * The piece's direction is its ORIGINAL X-direction (never mutated while blockaded).
     */
    private ValidationResult resolveAdvance(
        Piece piece, BoardPosition from, byte roll, ROBoard board, boolean homeGateOpen
    )
    {
        Direction direction = piece.direction();
        if (direction == null)
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }

        Optional<BoardPosition> geometric = board.destinationAfter(from, roll, direction, piece.colour);
        if (geometric.isEmpty())
        {
            // Overshoot past Home, or other impossible geometry (Rule 10).
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        BoardPosition geometricDest = geometric.get();

        // T-7 gate: entering needs a capture, and for CCW pieces this must be
        // the second approach pass (waived when the home gate has opened — a
        // last resort so a lone uncaptured piece can still finish the game).
        boolean enterOk = (piece.hasCaptured() || homeGateOpen)
            && (direction == Direction.CLOCKWISE || piece.approachPassCount() >= 1);
        GateResult gate = applyGate(from, geometricDest, roll, direction, piece.colour, enterOk, board);

        // PATH CHECK: standard-path segment only (never inside the home stretch).
        // Any intermediate cell holding an OPPONENT blockade blocks the move;
        // the piece may stop at the adjacent cell before the block. A blockade in
        // the cell right next to the mover leaves no room to move: no partial.
        if (from instanceof StandardPath)
        {
            Optional<PathBlock> blocked = firstPathBlock(
                from, roll, direction, gate.gateFailed(), piece.colour, board
            );
            if (blocked.isPresent())
            {
                return resolvePartialLanding(blocked.get(), gate.crossing(), piece.colour, board);
            }
        }

        return resolveLandingAt(from, gate.resolved(), geometricDest, 1, roll, direction,
            gate.crossing(), piece.colour, board);
    }

    // ------------------------------------------------------------ moving blockade

    private ValidationResult validateBlockadeMove(
        MoveBlockade moveBlockade, ROBoard board, byte roll, boolean homeGateOpen
    )
    {
        Blockade blockade = moveBlockade.blockade();
        if (blockade.size() < BlockadeConstants.MIN_BLOCKADE_SIZE)
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        // A blockade with any movement-restricted occupant (Briefing) cannot move.
        // The roll is NOT adjusted for blockade moves (effects never alter block moves).
        if (blockade.occupants().stream().anyMatch(p -> !p.state().canMove()))
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        byte steps = (byte) (roll / blockade.size());
        if (steps == 0)
        {
            // T-4: roll smaller than the blockade size moves the block nowhere.
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        Optional<BoardPosition> from = board.positionOf(blockade.occupants().get(0));
        if (from.isEmpty())
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }

        Colour colour = blockade.occupants().get(0).colour;
        Direction blockDirection = board.blockadeDirection(blockade);
        Optional<BoardPosition> geometric = board.destinationAfter(from.get(), steps, blockDirection, colour);
        if (geometric.isEmpty())
        {
            return ValidationResult.rejected(Optional.empty(), Optional.empty());
        }
        BoardPosition geometricDest = geometric.get();

        // The blockade enters the stretch
        // only if EVERY participant has captured at least one opponent piece
        // (waived when the home gate has opened).
        boolean allCaptured = blockade.occupants().stream().allMatch(Piece::hasCaptured) || homeGateOpen;
        GateResult gate = applyGate(
            from.get(), geometricDest, steps, blockDirection, colour, allCaptured, board
        );

        if (from.get() instanceof StandardPath)
        {
            Optional<PathBlock> blocked = firstPathBlock(
                from.get(), steps, blockDirection, gate.gateFailed(), colour, board
            );
            if (blocked.isPresent())
            {
                return resolvePartialLanding(blocked.get(), gate.crossing(), colour, board);
            }
        }

        return resolveLandingAt(
            from.get(), gate.resolved(), geometricDest, blockade.size(),
            steps,blockDirection, gate.crossing(), colour, board
        );
    }

    // ------------------------------------------------------------------- helpers

    private record GateResult(boolean crossing, BoardPosition resolved, boolean gateFailed) {}

    private record PathBlock(BoardPosition partialTarget, Piece blockingPiece) {}

    /**
     * Resolves the stretch-entry gate: when {@code entryAllowed} is false and the
     * geometric destination would enter the stretch from the ring, the mover
     * continues on the ring as if the stretch did not exist (gateFailed).
     */
    private static GateResult applyGate(
        BoardPosition from, BoardPosition geometricDest, int steps,
        Direction direction, Colour colour, boolean entryAllowed, ROBoard board
    )
    {
        boolean entersStretch = geometricDest instanceof HomeStretch || geometricDest instanceof Home;
        if (entersStretch && from instanceof StandardPath)
        {
            if (entryAllowed)
            {
                return new GateResult(true, geometricDest, false);
            }
            return new GateResult(
                true, board.ringContinuation(from, steps, direction), true
            );
        }
        // Landing exactly on the approach counts as passing it (Additional_Context #1).
        boolean crossing = reachesApproach(from, steps, direction, colour, board);
        return new GateResult(crossing, geometricDest, false);
    }

    /**
     * The landing resolution at {@code resolved} for a mover of {@code moverSize}
     * (1 for a single piece): empty -> placed; own single -> block formation;
     * own blockade -> joined; opponent single -> captured; opponent blockade ->
     * T-8 equal-size capture, else a partial stop or an illegal landing.
     */
    private static ValidationResult resolveLandingAt(
        BoardPosition from, BoardPosition resolved, BoardPosition geometricDest,
        int moverSize, int steps, Direction direction, boolean crossing, Colour colour, ROBoard board
    )
    {
        Optional<Movable> occupant = board.occupantAt(resolved);
        if (occupant.isEmpty())
        {
            return ValidationResult.resolved(resolved, Optional.empty(), Optional.empty(), crossing);
        }
        Movable landedOn = occupant.get();
        if (landedOn instanceof Piece own && own.colour == colour)
        {
            // Own single piece: block formation / merge.
            return ValidationResult.resolved(resolved, Optional.empty(), Optional.empty(), crossing);
        }
        if (landedOn instanceof Blockade ownBlockade && ownBlockade.occupants().get(0).colour == colour)
        {
            // Own blockade: join / merge.
            return ValidationResult.resolved(resolved, Optional.empty(), Optional.of(ownBlockade), crossing);
        }
        if (landedOn instanceof Piece opponent)
        {
            // Opponent single piece: capture.
            return ValidationResult.resolved(resolved, Optional.of(opponent), Optional.empty(), crossing);
        }
        // Opponent blockade: T-8 only for EQUAL sizes (moverSize 1 never matches a blockade).
        Blockade opponentBlockade = (Blockade) landedOn;
        if (opponentBlockade.size() == moverSize)
        {
            return ValidationResult.resolved(resolved, Optional.empty(), Optional.empty(), crossing);
        }
        if (!resolved.equals(geometricDest))
        {
            // The roll would have carried the mover PAST the blockade (gate continuation):
            // partial move to the adjacent cell before the block.
            BoardPosition partialTarget = board.ringContinuation(from, steps - 1, direction);
            return resolvePartialLanding(new PathBlock(partialTarget, opponentBlockade.occupants().get(0)),
                crossing, colour, board);
        }
        // Landing exactly ON the blockade with no "past": invalid, no partial.
        return ValidationResult.rejected(Optional.of(opponentBlockade.occupants().get(0)), Optional.empty());
    }

    /**
     * The landing rules also apply at the partial target: joining an own
     * blockade and capturing an opponent single are resolved here (an own
     * single means block formation, which the executor detects itself).
     */
    private static ValidationResult resolvePartialLanding(
        PathBlock pathBlock, boolean crossing, Colour colour, ROBoard board
    )
    {
        BoardPosition partialTarget = pathBlock.partialTarget();
        Optional<Movable> occupant = board.occupantAt(partialTarget);
        Optional<Piece> captured = Optional.empty();
        Optional<Blockade> joined = Optional.empty();
        if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
            && blockade.occupants().get(0).colour == colour)
        {
            joined = Optional.of(blockade);
        }
        else if (occupant.isPresent() && occupant.get() instanceof Piece victim && victim.colour != colour)
        {
            captured = Optional.of(victim);
        }
        return ValidationResult.resolvedPartial(
            pathBlock.blockingPiece(), partialTarget, captured, joined, crossing
        );
    }

    private static boolean reachesApproach(
        BoardPosition from, int steps, Direction direction, Colour colour, ROBoard board
    )
    {
        if (!(from instanceof StandardPath path))
        {
            return false;
        }
        int i = path.cellIndex();
        int approach = ((StandardPath) board.approachCellFor(colour)).cellIndex();
        int dist = direction == Direction.CLOCKWISE ? safeMod(approach - i) : safeMod(i - approach);
        return steps >= dist;
    }

    /**
     * Walks the standard-path segment of the move (never inside the stretch) and
     * returns the adjacent-before cell plus the first occupant of the first
     * opponent blockade hit. A blockade in the adjacent cell leaves no room to
     * move: no partial.
     */
    private static Optional<PathBlock> firstPathBlock(
        BoardPosition from, int steps, Direction direction, boolean gateFailed, Colour colour, ROBoard board
    )
    {
        int i = ((StandardPath) from).cellIndex();
        BoardPosition previous = from;
        for (int k = 1; k < steps; k++)
        {
            BoardPosition cellK;
            if (gateFailed)
            {
                cellK = new StandardPath((byte) safeMod(direction == Direction.CLOCKWISE ? i + k : i - k));
            }
            else
            {
                Optional<BoardPosition> posK = board.destinationAfter(from, k, direction, colour);
                if (posK.isEmpty() || posK.get() instanceof HomeStretch || posK.get() instanceof Home)
                {
                    // Entered the home stretch: no further path checks.
                    break;
                }
                cellK = posK.get();
            }
            Optional<Movable> occupant = board.occupantAt(cellK);
            if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
                && blockade.occupants().get(0).colour != colour)
            {
                if (k == 1)
                {
                    return Optional.empty();
                }
                return Optional.of(new PathBlock(previous, blockade.occupants().get(0)));
            }
            previous = cellK;
        }
        return Optional.empty();
    }

    private static int safeMod(int x)
    {
        return ((x % BoardConstants.STANDARD_PATH_LENGTH)    /** Executes a landing from a single source cell (base or a normal cell). */
 + BoardConstants.STANDARD_PATH_LENGTH)
            % BoardConstants.STANDARD_PATH_LENGTH;
    }
}
