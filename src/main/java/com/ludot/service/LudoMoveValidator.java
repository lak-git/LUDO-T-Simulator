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
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


/**
 * Full M3 validation. For every legal action it resolves exactly where the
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
            case MoveFrombase move -> validateExit(move, board, roll);
            case AdvancePiece advance -> validateAdvance(advance, board, roll, homeGateOpen);
            case MoveBlockade moveBlockade -> validateBlockadeMove(moveBlockade, board, roll, homeGateOpen);
            case NoLegalMove none -> new ValidationResult(true, Optional.empty(), Optional.empty());
        };
    }

    // ---------------------------------------------------------------- base exit

    private ValidationResult validateExit(MoveFrombase move, ROBoard board, byte roll)
    {
        Piece piece = move.piece();
        BoardPosition xCell = board.xCellFor(piece.colour);
        if (roll != DiceConstants.VALUE_TO_LEAVE_BASE)
        {
            // Rule 4: exiting the base requires a six.
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }

        Optional<Movable> occupant = board.occupantAt(xCell);
        if (occupant.isEmpty())
        {
            return resolved(true, xCell, Optional.empty(), Optional.empty(), false);
        }
        Movable onX = occupant.get();
        if (onX instanceof Piece other && other.colour == piece.colour)
        {
            // Own single piece on X: block formation (legal).
            return resolved(true, xCell, Optional.empty(), Optional.empty(), false);
        }
        if (onX instanceof Blockade ownBlockade && ownBlockade.occupants().get(0).colour == piece.colour)
        {
            // Own blockade on X: join it (legal).
            return resolved(true, xCell, Optional.empty(), Optional.of(ownBlockade), false);
        }
        if (onX instanceof Piece opponent)
        {
            // Opponent single piece on X: capture it (legal).
            return resolved(true, xCell, Optional.of(opponent), Optional.empty(), false);
        }
        // Opponent blockade on X: invalid, no partial is possible.
        Blockade opponentBlockade = (Blockade) onX;
        return new ValidationResult(false, Optional.of(opponentBlockade.occupants().get(0)), Optional.empty(),
            Optional.empty(), Optional.empty(), Optional.empty(), false);
    }

    // --------------------------------------------------------------- single piece

    private ValidationResult validateAdvance(AdvancePiece advance, ROBoard board, byte roll, boolean homeGateOpen)
    {
        Piece piece = advance.piece();
        // M4: an effect that forbids movement (Briefing) makes any advance invalid.
        if (!piece.state().canMove())
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        // M4: the state effect adjusts the roll (sick halves, energized doubles);
        // an adjusted value of zero means the piece cannot move this turn.
        byte effective = piece.state().adjustRoll(roll);
        if (effective == 0)
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        Optional<BoardPosition> from = board.positionOf(piece);
        if (from.isEmpty())
        {
            // Not on the board (still in base or already home): cannot advance.
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        return resolveAdvance(piece, from.get(), effective, board, homeGateOpen);
    }

    /**
     * Shared resolution logic for one piece moving {@code roll} cells from {@code from}.
     * The piece's direction is its ORIGINAL X-direction (never mutated while blockaded).
     */
    private ValidationResult resolveAdvance(Piece piece, BoardPosition from, byte roll, ROBoard board,
                                            boolean homeGateOpen)
    {
        Direction direction = piece.direction();
        if (direction == null)
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }

        Optional<BoardPosition> geometric = board.destinationAfter(from, roll, direction, piece.colour);
        if (geometric.isEmpty())
        {
            // Overshoot past Home, or other impossible geometry (Rule 10).
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        BoardPosition geometricDest = geometric.get();

        boolean entersStretch = geometricDest instanceof HomeStretch || geometricDest instanceof Home;
        boolean crossing;
        BoardPosition resolved;
        boolean gateFailed = false;

        if (entersStretch && from instanceof StandardPath)
        {
            // T-7 gate: entering needs a capture, and for CCW pieces this must be
            // the second approach pass. The gate only guards the ring->stretch
            // transition; a piece already in the stretch moves one-way. The gate
            // opens when the turn service's HOME_GATE_BUFFER has been reached
            // (all opponents home for that many consecutive turns) — a last
            // resort so a lone uncaptured piece can still finish the game.
            crossing = true;
            boolean enterOk = (piece.hasCaptured() || homeGateOpen)
                && (direction == Direction.CLOCKWISE || piece.approachPassCount() >= 1);
            if (enterOk)
            {
                resolved = geometricDest;
            }
            else
            {
                // Gate fails: the piece continues on the ring as if the stretch did not exist.
                gateFailed = true;
                resolved = ringContinuation(from, roll, direction);
            }
        }
        else
        {
            // Landing exactly on the approach counts as passing it (Additional_Context #1).
            crossing = reachesApproach(from, roll, direction, piece.colour, board);
            resolved = geometricDest;
        }

        // PATH CHECK: standard-path segment only (never inside the home stretch).
        // Any intermediate cell holding an OPPONENT blockade blocks the move;
        // the piece may stop at the adjacent cell before the block. A blockade in
        // the cell right next to the mover leaves no room to move: no partial.
        if (from instanceof StandardPath)
        {
            Optional<PathBlock> blocked = firstBlockingPartial(from, roll, direction, gateFailed, piece.colour, board);
            if (blocked.isPresent())
            {
                return resolvePartialLanding(blocked.get(), crossing, piece.colour, board);
            }
        }

        // LANDING at the resolved destination.
        Optional<Movable> occupant = board.occupantAt(resolved);
        if (occupant.isEmpty())
        {
            return resolved(true, resolved, Optional.empty(), Optional.empty(), crossing);
        }
        Movable landedOn = occupant.get();
        if (landedOn instanceof Piece own && own.colour == piece.colour)
        {
            // Own single piece: block formation.
            return resolved(true, resolved, Optional.empty(), Optional.empty(), crossing);
        }
        if (landedOn instanceof Blockade ownBlockade && ownBlockade.occupants().get(0).colour == piece.colour)
        {
            // Own blockade: join.
            return resolved(true, resolved, Optional.empty(), Optional.of(ownBlockade), crossing);
        }
        if (landedOn instanceof Piece opponent)
        {
            // Opponent single piece: capture.
            return resolved(true, resolved, Optional.of(opponent), Optional.empty(), crossing);
        }
        // Opponent blockade at the landing cell.
        Blockade opponentBlockade = (Blockade) landedOn;
        if (!resolved.equals(geometricDest))
        {
            // The roll would have carried the piece PAST the blockade (gate continuation):
            // partial move to the adjacent cell before the block.
            BoardPosition partialTarget = ringContinuation(from, roll - 1, direction);
            return resolvePartialLanding(new PathBlock(partialTarget, opponentBlockade.occupants().get(0)),
                crossing, piece.colour, board);
        }
        // Landing exactly ON the blockade with no "past": invalid, no partial.
        return new ValidationResult(false, Optional.of(opponentBlockade.occupants().get(0)), Optional.empty(),
            Optional.empty(), Optional.empty(), Optional.empty(), crossing);
    }

    // ------------------------------------------------------------ moving blockade

    private ValidationResult validateBlockadeMove(MoveBlockade moveBlockade, ROBoard board, byte roll,
                                                  boolean homeGateOpen)
    {
        Blockade blockade = moveBlockade.blockade();
        if (blockade.size() < BlockadeConstants.MIN_BLOCKADE_SIZE)
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        // M4: a blockade with any movement-restricted occupant (Briefing) cannot move.
        // The roll is NOT adjusted for blockade moves (effects never alter block moves).
        if (blockade.occupants().stream().anyMatch(p -> !p.state().canMove()))
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        byte steps = (byte) (roll / blockade.size());
        if (steps == 0)
        {
            // T-4: roll smaller than the blockade size moves the block nowhere.
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        Optional<BoardPosition> from = board.positionOf(blockade.occupants().get(0));
        if (from.isEmpty())
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }

        Colour colour = blockade.occupants().get(0).colour;
        Direction blockDirection = blockadeDirection(blockade, board);
        Optional<BoardPosition> geometric = board.destinationAfter(from.get(), steps, blockDirection, colour);
        if (geometric.isEmpty())
        {
            return new ValidationResult(false, Optional.empty(), Optional.empty());
        }
        BoardPosition geometricDest = geometric.get();

        boolean entersStretch = geometricDest instanceof HomeStretch || geometricDest instanceof Home;
        boolean crossing;
        BoardPosition resolved;
        boolean gateFailed = false;

        if (entersStretch && from.get() instanceof StandardPath)
        {
            crossing = true;
            // INTERPRETATION (flagged in report): the blockade enters the stretch
            // only if EVERY participant has captured at least one opponent piece
            // (waived when the home gate has opened).
            boolean allCaptured = blockade.occupants().stream().allMatch(Piece::hasCaptured)
                || homeGateOpen;
            if (allCaptured)
            {
                resolved = geometricDest;
            }
            else
            {
                gateFailed = true;
                resolved = ringContinuation(from.get(), steps, blockDirection);
            }
        }
        else
        {
            crossing = reachesApproach(from.get(), steps, blockDirection, colour, board);
            resolved = geometricDest;
        }

        if (from.get() instanceof StandardPath)
        {
            Optional<PathBlock> blocked = firstBlockingPartial(from.get(), steps, blockDirection, gateFailed,
                colour, board);
            if (blocked.isPresent())
            {
                return resolvePartialLanding(blocked.get(), crossing, colour, board);
            }
        }

        Optional<Movable> occupant = board.occupantAt(resolved);
        if (occupant.isEmpty())
        {
            return resolved(true, resolved, Optional.empty(), Optional.empty(), crossing);
        }
        Movable landedOn = occupant.get();
        if (landedOn instanceof Piece own && own.colour == colour)
        {
            // Own single piece: merge (the rule may grow the block).
            return resolved(true, resolved, Optional.empty(), Optional.empty(), crossing);
        }
        if (landedOn instanceof Blockade ownBlockade && ownBlockade.occupants().get(0).colour == colour)
        {
            // Own blockade: merge.
            return resolved(true, resolved, Optional.empty(), Optional.of(ownBlockade), crossing);
        }
        if (landedOn instanceof Piece opponent)
        {
            // Opponent single piece: captured by the moving blockade.
            return resolved(true, resolved, Optional.of(opponent), Optional.empty(), crossing);
        }
        // Opponent blockade: T-8 only for EQUAL sizes; otherwise blocked/partial (Q2).
        Blockade opponentBlockade = (Blockade) landedOn;
        if (opponentBlockade.size() == blockade.size())
        {
            return resolved(true, resolved, Optional.empty(), Optional.empty(), crossing);
        }
        if (!resolved.equals(geometricDest))
        {
            BoardPosition partialTarget = ringContinuation(from.get(), steps - 1, blockDirection);
            return resolvePartialLanding(new PathBlock(partialTarget, opponentBlockade.occupants().get(0)),
                crossing, colour, board);
        }
        return new ValidationResult(false, Optional.of(opponentBlockade.occupants().get(0)), Optional.empty(),
            Optional.empty(), Optional.empty(), Optional.empty(), crossing);
    }

    // ------------------------------------------------------------------- helpers

    private record PathBlock(BoardPosition partialTarget, Piece blockingPiece) {}

    private static ValidationResult resolved(boolean legal, BoardPosition destination, Optional<Piece> captured,
                                             Optional<Blockade> joined, boolean crossing)
    {
        return new ValidationResult(legal, Optional.empty(), Optional.empty(), Optional.of(destination),
            captured, joined, crossing);
    }

    /**
     * The landing rules also apply at the partial target: joining an own
     * blockade and capturing an opponent single are resolved here (an own
     * single means block formation, which the executor detects itself).
     */
    private static ValidationResult resolvePartialLanding(PathBlock pathBlock, boolean crossing, Colour colour,
                                                          ROBoard board)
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
        return new ValidationResult(true, Optional.ofNullable(pathBlock.blockingPiece()),
            Optional.of(partialTarget), Optional.of(partialTarget), captured, joined, crossing);
    }

    /** The ring cell reached by {@code steps} cells if the home stretch did not exist. */
    private static BoardPosition ringContinuation(BoardPosition from, int steps, Direction direction)
    {
        int i = ((StandardPath) from).cellIndex();
        int target = direction == Direction.CLOCKWISE ? i + steps : i - steps;
        return new StandardPath((byte) safeMod(target));
    }

    private static boolean reachesApproach(BoardPosition from, int steps, Direction direction, Colour colour,
                                           ROBoard board)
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
     * opponent blockade hit.
     */
    private static Optional<PathBlock> firstBlockingPartial(BoardPosition from, int steps, Direction direction,
                                                            boolean gateFailed, Colour colour, ROBoard board)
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
                // A blockade in the adjacent cell leaves no room to move: no partial.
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

    /**
     * T-4 direction: the direction of the member with the longest remaining
     * geometric distance to home; tie -> CLOCKWISE. All members share one cell,
     * so the first member decides.
     * CW member at i -> (approach - i) mod 52 + 6; CCW member at i -> (i - approach) mod 52 + 6.
     */
    private static Direction blockadeDirection(Blockade blockade, ROBoard board)
    {
        Colour colour = blockade.occupants().get(0).colour;
        Optional<BoardPosition> position = board.positionOf(blockade.occupants().get(0));
        if (position.isEmpty() || !(position.get() instanceof StandardPath path))
        {
            // In the stretch (one-way) or absent: default clockwise.
            return Direction.CLOCKWISE;
        }
        int i = path.cellIndex();
        int approach = ((StandardPath) board.approachCellFor(colour)).cellIndex();
        int clockwiseDistance = safeMod(approach - i) + BoardConstants.HOME_STRETCH_LENGTH + 1;
        int counterDistance = safeMod(i - approach) + BoardConstants.HOME_STRETCH_LENGTH + 1;
        return clockwiseDistance >= counterDistance ? Direction.CLOCKWISE : Direction.COUNTERCLOCKWISE;
    }

    private static int safeMod(int x)
    {
        return ((x % BoardConstants.STANDARD_PATH_LENGTH) + BoardConstants.STANDARD_PATH_LENGTH)
            % BoardConstants.STANDARD_PATH_LENGTH;
    }
}
