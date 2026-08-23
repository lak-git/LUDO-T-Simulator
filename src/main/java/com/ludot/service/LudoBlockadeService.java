package com.ludot.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.BlockadeConstants;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.board.ROBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.ValidationResult;


/**
 * T-4/T-5/T-6/T-8: everything about moving and breaking blockades. Move
 * resolution is delegated to the injected validator; leaver moves of a forced
 * break go through the standard single-piece validator + executor pipeline.
 */
public class LudoBlockadeService implements BlockadeService
{
    private final MoveValidator validator;
    private final MoveExecutor executor;


    public LudoBlockadeService(MoveValidator validator, MoveExecutor executor)
    {
        this.validator = validator;
        this.executor = executor;
    }

    @Override
    public Optional<Blockade> blockadeAt(BoardPosition position, ROBoard board)
    {
        Optional<Movable> occupant = board.occupantAt(position);
        if (occupant.isPresent() && occupant.get() instanceof Blockade blockade)
        {
            return Optional.of(blockade);
        }
        return Optional.empty();
    }

    @Override
    public MoveOutcome moveBlockade(Blockade blockade, byte roll, Board board, Colour colour,
                                    boolean homeGateOpen)
    {
        byte steps = (byte) (roll / blockade.size());
        if (steps == 0)
        {
            // T-4: the roll is too small to move the block; it stays put.
            return new MoveOutcome(null, null, Optional.empty(), Optional.empty());
        }

        Optional<BoardPosition> from = board.positionOf(blockade.occupants().get(0));
        if (from.isEmpty())
        {
            return new MoveOutcome(null, null, Optional.empty(), Optional.empty());
        }

        ValidationResult validation = validator.validateMove(new MoveBlockade(blockade, roll), board, roll,
            homeGateOpen);
        if (!validation.isLegal())
        {
            return new MoveOutcome(null, null, Optional.empty(), Optional.empty());
        }

        Direction blockDirection = blockadeDirection(blockade, board);
        blockade.changeDirection(blockDirection);
        BoardPosition resolved = validation.resolvedDestination().orElseThrow();

        // Capture of an opponent single piece: every participant counts a capture.
        if (validation.capturedPiece().isPresent())
        {
            Piece victim = validation.capturedPiece().get();
            board.clear(resolved);
            victim.resetToBase();
            for (Piece participant : blockade.occupants())
            {
                participant.recordCapture();
            }
            board.clear(from.get());
            board.place(blockade, resolved);
            finishApproachCrossing(validation, blockade);
            return new MoveOutcome(from.get(), resolved, Optional.of(victim), Optional.empty());
        }

        // Merge into an own single piece or an own blockade (occupants join order preserved).
        Optional<Blockade> joined = validation.blockadeToJoin();
        Optional<Movable> occupant = board.occupantAt(resolved);
        if (joined.isPresent())
        {
            Blockade merged = joined.get();
            for (Piece participant : blockade.occupants())
            {
                merged.addOccupant(participant);
            }
            board.clear(from.get());
            finishApproachCrossing(validation, blockade);
            return new MoveOutcome(from.get(), resolved, Optional.empty(), Optional.of(merged));
        }
        if (occupant.isPresent() && occupant.get() instanceof Piece own && own.colour == colour)
        {
            List<Piece> occupants = new ArrayList<>();
            occupants.add(own);
            occupants.addAll(blockade.occupants());
            Blockade merged = new Blockade(occupants);
            board.clear(resolved);
            board.clear(from.get());
            board.place(merged, resolved);
            finishApproachCrossing(validation, blockade);
            return new MoveOutcome(from.get(), resolved, Optional.empty(), Optional.of(merged));
        }

        // T-8: landing on an EQUAL-size opponent blockade captures it.
        Optional<Blockade> capturedBlockade = Optional.empty();
        if (occupant.isPresent() && occupant.get() instanceof Blockade opponentBlockade
            && opponentBlockade.occupants().get(0).colour != colour
            && opponentBlockade.size() == blockade.size())
        {
            capturedBlockade = Optional.of(opponentBlockade);
            for (Piece victim : opponentBlockade.occupants())
            {
                victim.resetToBase();
            }
            for (Piece participant : blockade.occupants())
            {
                participant.recordCapture();
            }
            board.clear(resolved);
        }

        // Empty cell, partial stop, or T-8 takeover: the blockade moves as a unit.
        board.clear(from.get());
        board.place(blockade, resolved);
        finishApproachCrossing(validation, blockade);
        return new MoveOutcome(from.get(), resolved, Optional.empty(), Optional.empty(), capturedBlockade);
    }

    @Override
    public List<MoveOutcome> forceBreak(Player player, Board board)
    {
        Optional<Blockade> oldest = oldestBlockadeOf(player, board);
        if (oldest.isEmpty())
        {
            return Collections.emptyList();
        }
        Blockade blockade = oldest.get();
        Optional<BoardPosition> cell = board.positionOf(blockade.occupants().get(0));
        if (cell.isEmpty())
        {
            return Collections.emptyList();
        }

        // The first-joined occupant stays (T-6); the rest leave LIFO.
        List<Piece> leavers = new ArrayList<>();
        for (int i = blockade.size() - 1; i >= 1; i--)
        {
            leavers.add(blockade.occupants().get(i));
        }

        byte units = (byte) (BlockadeConstants.FORCED_BREAK_TOTAL_CELLS / leavers.size());
        List<MoveOutcome> outcomes = new ArrayList<>();

        for (Piece leaver : leavers)
        {
            // Each leaver moves in its ORIGINAL direction (its stored direction,
            // never mutated while blockaded) using the standard single-piece
            // resolution: captures and partials allowed. The executor's T-5
            // breaking logic removes the leaver from the blockade. The home gate
            // stays closed here: a forced break is not a gate-buffered turn.
            ValidationResult validation = validator.validateMove(new AdvancePiece(leaver, units), board, units,
                false);
            if (!validation.isLegal())
            {
                // INTERPRETATION (flagged): an impossible leaver move keeps that
                // leaver in the blockade; the other leavers still break away.
                continue;
            }
            outcomes.add(executor.execute(new AdvancePiece(leaver, units), validation, board));
        }
        return outcomes;
    }

    private static Optional<Blockade> oldestBlockadeOf(Player player, Board board)
    {
        Blockade oldest = null;
        byte oldestSequence = Byte.MAX_VALUE;
        for (byte i = 0; i < BoardConstants.STANDARD_PATH_LENGTH; i++)
        {
            Optional<Blockade> candidate = candidateAt(new StandardPath(i), player.colour(), board);
            if (candidate.isPresent() && candidate.get().formationSequence() < oldestSequence)
            {
                oldest = candidate.get();
                oldestSequence = candidate.get().formationSequence();
            }
        }
        for (byte offset = 0; offset < BoardConstants.HOME_STRETCH_LENGTH; offset++)
        {
            Optional<Blockade> candidate = candidateAt(new HomeStretch(player.colour(), offset), player.colour(), board);
            if (candidate.isPresent() && candidate.get().formationSequence() < oldestSequence)
            {
                oldest = candidate.get();
                oldestSequence = candidate.get().formationSequence();
            }
        }
        return Optional.ofNullable(oldest);
    }

    private static Optional<Blockade> candidateAt(BoardPosition position, Colour colour, ROBoard board)
    {
        Optional<Movable> occupant = board.occupantAt(position);
        if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
            && blockade.occupants().get(0).colour == colour)
        {
            return Optional.of(blockade);
        }
        return Optional.empty();
    }

    private static void finishApproachCrossing(ValidationResult validation, Blockade blockade)
    {
        if (validation.crossesApproach())
        {
            for (Piece participant : blockade.occupants())
            {
                participant.incrementApproachPassCount();
            }
        }
    }

    /**
     * T-4 direction: the direction of the member with the longest remaining
     * geometric distance to home; tie -> CLOCKWISE.
     * CW member at i -> (approach - i) mod 52 + 6; CCW member at i -> (i - approach) mod 52 + 6.
     */
    private static Direction blockadeDirection(Blockade blockade, ROBoard board)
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

    private static int safeMod(int x)
    {
        return ((x % BoardConstants.STANDARD_PATH_LENGTH) + BoardConstants.STANDARD_PATH_LENGTH)
            % BoardConstants.STANDARD_PATH_LENGTH;
    }
}
