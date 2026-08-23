package com.ludot.service;

import java.util.List;
import java.util.Optional;
import com.ludot.model.board.Board;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.ValidationResult;


/**
 * Executes validated actions; it does NOT validate or recompute — it consumes
 * the ValidationResult's resolution (resolvedDestination / capturedPiece /
 * blockadeToJoin / crossesApproach) produced by the validator.
 */
public class LudoMoveExecutor implements MoveExecutor
{
    @Override
    public MoveOutcome execute(PlayerAction action, ValidationResult validation, Board board)
    {
        return switch (action)
        {
            case MoveFrombase move -> executeExit(move, validation, board);
            case AdvancePiece advance -> executeAdvance(advance, validation, board);
            // MoveBlockade is executed by the blockade service via the turn service
            // (it needs the blockade's own move arithmetic); never reaches here.
            case MoveBlockade moveBlockade ->
                throw new IllegalStateException("MoveBlockade is executed by the blockade service");
            // Nothing executed: null from/to is the documented representation.
            case NoLegalMove none -> new MoveOutcome(null, null, Optional.empty(), Optional.empty());
        };
    }

    private MoveOutcome executeExit(MoveFrombase move, ValidationResult validation, Board board)
    {
        Piece piece = move.piece();
        BoardPosition xCell = board.xCellFor(piece.colour);
        // Direction was ALREADY set by the turn service's coin toss (T-1).
        return land(piece, new Base(), xCell, validation, board, false);
    }

    private MoveOutcome executeAdvance(AdvancePiece advance, ValidationResult validation, Board board)
    {
        Piece piece = advance.piece();
        BoardPosition from = board.positionOf(piece).orElseThrow();

        // T-5 break: a piece leaving its blockade keeps its ORIGINAL direction —
        // piece.direction() was never mutated while blockaded, so nothing to revert.
        // Remove the leaver and fix the source cell's occupant; the remainder
        // (single stayer or smaller blockade) keeps occupying the source cell.
        boolean sourceHandled = false;
        if (board.occupantAt(from).orElse(null) instanceof Blockade blockade && blockade.contains(piece))
        {
            blockade.removeOccupant(piece);
            board.clear(from);
            board.place(blockade.size() == 1 ? blockade.occupants().get(0) : blockade, from);
            sourceHandled = true;
        }

        return land(piece, from, validation.resolvedDestination().orElseThrow(), validation, board, sourceHandled);
    }

    /**
     * Shared landing execution: captures the victim, joins the target blockade,
     * forms a block with an own single piece, or simply moves.
     * {@code sourceHandled} is true when the mover already left its source cell
     * (breaking move) so the source cell must not be cleared again.
     */
    private MoveOutcome land(Piece piece, BoardPosition from, BoardPosition resolvedDest,
                             ValidationResult validation, Board board, boolean sourceHandled)
    {
        Optional<Piece> captured = validation.capturedPiece();
        Optional<Blockade> joined = validation.blockadeToJoin();
        Optional<Blockade> formed = Optional.empty();

        if (captured.isPresent())
        {
            // Rule 6 + T-9: the victim is fully reset and returned to base;
            // the capturer's capture count increments (T-7 gate).
            Piece victim = captured.get();
            board.clear(resolvedDest);
            victim.resetToBase();
            piece.recordCapture();
            if (!sourceHandled)
            {
                board.clear(from);
            }
            board.place(piece, resolvedDest);
        }
        else if (joined.isPresent())
        {
            // Join an own blockade: it grows in place; the mover's old cell clears.
            Blockade blockade = joined.get();
            if (!sourceHandled)
            {
                board.clear(from);
            }
            blockade.addOccupant(piece);
            formed = Optional.of(blockade);
        }
        else if (board.occupantAt(resolvedDest).orElse(null) instanceof Piece existing
            && existing.colour == piece.colour && existing != piece)
        {
            // Block formation: the existing piece is FIRST in join order and the
            // mover is appended, so LIFO break order matches the locked ruling.
            if (!sourceHandled)
            {
                board.clear(from);
            }
            board.clear(resolvedDest);
            Blockade blockade = new Blockade(List.of(existing, piece));
            board.place(blockade, resolvedDest);
            formed = Optional.of(blockade);
        }
        else if (board.occupantAt(resolvedDest).orElse(null) instanceof Blockade ownBlockade
            && ownBlockade.occupants().get(0).colour == piece.colour)
        {
            // Defensive: a partial landing on an own blockade joins it (the
            // validator normally pre-resolves this into blockadeToJoin).
            if (!sourceHandled)
            {
                board.clear(from);
            }
            ownBlockade.addOccupant(piece);
            formed = Optional.of(ownBlockade);
        }
        else
        {
            if (!sourceHandled)
            {
                board.clear(from);
            }
            board.place(piece, resolvedDest);
        }

        if (validation.crossesApproach())
        {
            piece.incrementApproachPassCount();
        }

        return new MoveOutcome(piece, from, resolvedDest, captured, formed);
    }
}
