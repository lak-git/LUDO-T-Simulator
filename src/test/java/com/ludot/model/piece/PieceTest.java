package com.ludot.model.piece;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.effect.Energized;
import com.ludot.model.effect.Normal;


public class PieceTest
{
    @Test
    public void constructorDefaultsArePerRules()
    {
        Piece piece = new Piece(Colour.GREEN, (byte) 2);

        assertEquals(Colour.GREEN, piece.colour);
        assertEquals(2, piece.index);
        // T-1: direction is null until the piece first exits the base.
        assertNull(piece.direction());
        assertTrue(piece.state() instanceof Normal);
        assertEquals(0, piece.captureCount());
        assertEquals(0, piece.approachPassCount());
    }

    @Test
    public void setDirectionIsReflected()
    {
        Piece piece = new Piece(Colour.YELLOW, (byte) 1);

        piece.setDirection(Direction.COUNTERCLOCKWISE);

        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());
    }

    @Test
    public void flipDirectionTogglesClockwiseAndBack()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.setDirection(Direction.CLOCKWISE);

        piece.flipDirection();
        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());

        piece.flipDirection();
        assertEquals(Direction.CLOCKWISE, piece.direction());
    }

    @Test(expected = IllegalStateException.class)
    public void flipDirectionWhenNullThrows()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);

        piece.flipDirection();
    }

    @Test
    public void applyEffectIsReflected()
    {
        Piece piece = new Piece(Colour.RED, (byte) 3);
        Energized energized = new Energized();

        piece.applyEffect(energized);

        assertEquals(energized, piece.state());
    }

    @Test
    public void recordCaptureIncrementsAndHasCapturedTracksIt()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 4);

        assertFalse(piece.hasCaptured());

        piece.recordCapture();
        assertTrue(piece.hasCaptured());
        assertEquals(1, piece.captureCount());

        piece.recordCapture();
        assertEquals(2, piece.captureCount());
    }

    @Test
    public void resetToBaseWipesAllPieceInfo()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        piece.setDirection(Direction.CLOCKWISE);
        piece.applyEffect(new Energized());
        piece.recordCapture();
        piece.incrementApproachPassCount();
        piece.incrementApproachPassCount();

        piece.resetToBase();

        // T-9: a captured piece returned to base loses all its information.
        assertNull(piece.direction());
        assertTrue(piece.state() instanceof Normal);
        assertEquals(0, piece.captureCount());
        assertFalse(piece.hasCaptured());
        assertEquals(0, piece.approachPassCount());
    }

    @Test
    public void approachPassCountLifecycle()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 4);

        assertEquals(0, piece.approachPassCount());

        piece.incrementApproachPassCount();
        assertEquals(1, piece.approachPassCount());

        piece.incrementApproachPassCount();
        assertEquals(2, piece.approachPassCount());
    }
}
