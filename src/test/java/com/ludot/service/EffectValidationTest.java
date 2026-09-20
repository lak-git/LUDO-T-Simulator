package com.ludot.service;

import static com.ludot.service.MoveValidatorTestSupport.piece;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.effect.Briefing;
import com.ludot.model.effect.Energized;
import com.ludot.model.effect.Sick;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.ValidationResult;


public class EffectValidationTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();
    private final LudoMoveValidator validator = new LudoMoveValidator();

    @Test
    public void sickPieceHalvesTheRollBeforeResolving()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new Sick());
        board.place(piece, new StandardPath((byte) 10));

        // Roll 5 / 2 = 2 cells: 10 -> 12.
        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 5), board, (byte) 5, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 12), result.resolvedDestination().get());
    }

    @Test
    public void sickPieceWithARollThatHalvesToZeroIsInvalid()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new Sick());
        board.place(piece, new StandardPath((byte) 10));

        // Roll 1 / 2 = 0 cells: the advance is invalid.
        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 1), board, (byte) 1, false);

        assertFalse(result.legal());
    }

    @Test
    public void energizedPieceDoublesTheRollBeforeResolving()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new Energized());
        board.place(piece, new StandardPath((byte) 10));

        // Roll 3 * 2 = 6 cells: 10 -> 16.
        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 3), board, (byte) 3, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 16), result.resolvedDestination().get());
    }

    @Test
    public void briefingPieceCannotAdvance()
    {
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.applyEffect(new Briefing());
        board.place(piece, new StandardPath((byte) 10));

        ValidationResult result = validator.validateMove(new AdvancePiece(piece, (byte) 3), board, (byte) 3, false);

        assertFalse(result.legal());
    }

    @Test
    public void blockadeWithABriefingOccupantCannotMove()
    {
        Piece first = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        second.applyEffect(new Briefing());
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(blockade, new StandardPath((byte) 10));

        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 4), board, (byte) 4, false);

        assertFalse(result.legal());
    }

    @Test
    public void blockadeMoveRollIsNeverAdjustedByEffects()
    {
        Piece first = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        first.applyEffect(new Energized());
        second.applyEffect(new Energized());
        Blockade blockade = new Blockade(List.of(first, second));
        board.place(blockade, new StandardPath((byte) 10));

        // Even energized occupants do not double the block roll: 6 / 2 = 3
        // steps (not 6) — CCW from 10 -> 7 (10 - 3).
        ValidationResult result = validator.validateMove(new MoveBlockade(blockade, (byte) 6), board, (byte) 6, false);

        assertTrue(result.legal());
        assertEquals(new StandardPath((byte) 7), result.resolvedDestination().get());
    }
}
