package com.ludot.model.board;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class FourPlayerBoardTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();

    @Test
    public void xCellForReturnsExpectedCells()
    {
        assertEquals(new StandardPath((byte) 0), board.xCellFor(Colour.YELLOW));
        assertEquals(new StandardPath((byte) 13), board.xCellFor(Colour.BLUE));
        assertEquals(new StandardPath((byte) 26), board.xCellFor(Colour.RED));
        assertEquals(new StandardPath((byte) 39), board.xCellFor(Colour.GREEN));
    }

    @Test
    public void approachCellForReturnsExpectedCells()
    {
        assertEquals(new StandardPath((byte) 46), board.approachCellFor(Colour.YELLOW));
        assertEquals(new StandardPath((byte) 7), board.approachCellFor(Colour.BLUE));
        assertEquals(new StandardPath((byte) 20), board.approachCellFor(Colour.RED));
        assertEquals(new StandardPath((byte) 33), board.approachCellFor(Colour.GREEN));
    }

    @Test
    public void placeAndQueryOnStandardPath()
    {
        StandardPath position = new StandardPath((byte) 10);
        Piece piece = new Piece(Colour.RED, (byte) 1);

        assertTrue(board.isEmpty(position));

        board.place(piece, position);

        assertFalse(board.isEmpty(position));
        assertTrue(board.occupantAt(position).isPresent());
        assertSame(piece, board.occupantAt(position).get());

        board.clear(position);

        assertTrue(board.isEmpty(position));
        assertFalse(board.occupantAt(position).isPresent());
    }

    @Test
    public void placeAndQueryOnHomeStretch()
    {
        HomeStretch position = new HomeStretch(Colour.GREEN, (byte) 2);
        Piece piece = new Piece(Colour.GREEN, (byte) 3);

        assertTrue(board.isEmpty(position));

        board.place(piece, position);

        assertFalse(board.isEmpty(position));
        assertSame(piece, board.occupantAt(position).get());

        board.clear(position);

        assertTrue(board.isEmpty(position));
    }

    @Test
    public void placeReplacesExistingOccupant()
    {
        StandardPath position = new StandardPath((byte) 5);
        Piece first = new Piece(Colour.BLUE, (byte) 1);
        Piece second = new Piece(Colour.BLUE, (byte) 2);

        board.place(first, position);
        board.place(second, position);

        assertSame(second, board.occupantAt(position).get());
    }

    @Test
    public void baseAndHomeHaveNoOccupant()
    {
        assertTrue(board.isEmpty(new Base()));
        assertTrue(board.isEmpty(new Home()));
        assertFalse(board.occupantAt(new Base()).isPresent());
        assertFalse(board.occupantAt(new Home()).isPresent());
    }

    @Test
    public void mysteryCellDefaultsToNullUntilSpawned()
    {
        assertNull(board.currentMysteryCell());
    }

    @Test
    public void mysteryCellCanBeUpdatedAndReadBack()
    {
        MysteryCell mysteryCell = new MysteryCell(new StandardPath((byte) 30), (byte) 4);

        board.updateMysteryCell(mysteryCell);

        assertSame(mysteryCell, board.currentMysteryCell());
    }

    // ---------- M2/M3: destinationAfter / positionOf / isAtHome ----------

    @Test
    public void destinationAfterWrapsForwardAcrossTheStandardPath()
    {
        assertEquals(new StandardPath((byte) 1),
            board.destinationAfter(new StandardPath((byte) 50), 3, Direction.CLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterLandingExactlyOnApproachStaysOnStandardPath()
    {
        // Red approach cell is 20; from 18 with 2 steps the approach is hit exactly.
        assertEquals(new StandardPath((byte) 20),
            board.destinationAfter(new StandardPath((byte) 18), 2, Direction.CLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterPassingApproachEntersHomeStretchAtRightOffset()
    {
        // From 18, red's approach (20) is 2 cells away; 5 steps leaves 2 into the stretch.
        assertEquals(new HomeStretch(Colour.RED, (byte) 2),
            board.destinationAfter(new StandardPath((byte) 18), 5, Direction.CLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterExactLandingOnHome()
    {
        // 2 to the approach, then 6 more lands exactly on Home.
        assertEquals(new Home(),
            board.destinationAfter(new StandardPath((byte) 18), 8, Direction.CLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterOvershootingHomeIsImpossible()
    {
        assertFalse(board.destinationAfter(new StandardPath((byte) 18), 9, Direction.CLOCKWISE, Colour.RED).isPresent());
    }

    @Test
    public void destinationAfterFromHomeStretchAdvancesAndReachesHomeExactly()
    {
        assertEquals(new HomeStretch(Colour.GREEN, (byte) 3),
            board.destinationAfter(new HomeStretch(Colour.GREEN, (byte) 0), 3, Direction.CLOCKWISE,
                Colour.GREEN).get());
        assertEquals(new Home(),
            board.destinationAfter(new HomeStretch(Colour.GREEN, (byte) 3), 2, Direction.CLOCKWISE,
                Colour.GREEN).get());
    }

    @Test
    public void destinationAfterFromHomeStretchOvershootIsImpossible()
    {
        assertFalse(board.destinationAfter(new HomeStretch(Colour.GREEN, (byte) 3), 3, Direction.CLOCKWISE,
            Colour.GREEN).isPresent());
    }

    @Test
    public void destinationAfterFromBaseOrHomeIsImpossible()
    {
        assertFalse(board.destinationAfter(new Base(), 3, Direction.CLOCKWISE, Colour.RED).isPresent());
        assertFalse(board.destinationAfter(new Home(), 3, Direction.CLOCKWISE, Colour.RED).isPresent());
    }

    // ---------- M3: counterclockwise geometry ----------

    @Test
    public void destinationAfterCounterclockwiseWrapsBackwardAcrossZero()
    {
        assertEquals(new StandardPath((byte) 51),
            board.destinationAfter(new StandardPath((byte) 0), 1, Direction.COUNTERCLOCKWISE, Colour.RED).get());
        assertEquals(new StandardPath((byte) 0),
            board.destinationAfter(new StandardPath((byte) 3), 3, Direction.COUNTERCLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterCounterclockwiseShortOfApproachStaysOnRing()
    {
        // From 24 CCW with 3 steps: target 21; red approach 20 is 4 cells away.
        assertEquals(new StandardPath((byte) 21),
            board.destinationAfter(new StandardPath((byte) 24), 3, Direction.COUNTERCLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterCounterclockwiseLandingExactlyOnApproach()
    {
        // From 22 CCW with 2 steps lands exactly on red approach 20.
        assertEquals(new StandardPath((byte) 20),
            board.destinationAfter(new StandardPath((byte) 22), 2, Direction.COUNTERCLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterCounterclockwisePassingApproachEntersStretch()
    {
        // From 22 CCW with 5 steps: 2 to the approach, remaining 2 into the stretch.
        assertEquals(new HomeStretch(Colour.RED, (byte) 2),
            board.destinationAfter(new StandardPath((byte) 22), 5, Direction.COUNTERCLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterCounterclockwiseExactLandingOnHome()
    {
        // From 22 CCW with 8 steps: 2 to approach + 6 -> Home.
        assertEquals(new Home(),
            board.destinationAfter(new StandardPath((byte) 22), 8, Direction.COUNTERCLOCKWISE, Colour.RED).get());
    }

    @Test
    public void destinationAfterCounterclockwiseOvershootIsImpossible()
    {
        assertFalse(board.destinationAfter(new StandardPath((byte) 22), 9, Direction.COUNTERCLOCKWISE,
            Colour.RED).isPresent());
    }

    @Test
    public void destinationAfterCounterclockwiseFarFromApproachWrapsTheRing()
    {
        // From 5 CCW: dist to approach 20 is (5-20) mod 52 = 37; 4 steps -> target 1.
        assertEquals(new StandardPath((byte) 1),
            board.destinationAfter(new StandardPath((byte) 5), 4, Direction.COUNTERCLOCKWISE, Colour.RED).get());
    }

    @Test
    public void homeStretchIsOneWayEvenCounterclockwise()
    {
        // The stretch ignores direction (T-7): always toward Home.
        assertEquals(new HomeStretch(Colour.RED, (byte) 3),
            board.destinationAfter(new HomeStretch(Colour.RED, (byte) 0), 3, Direction.COUNTERCLOCKWISE,
                Colour.RED).get());
        assertFalse(board.destinationAfter(new HomeStretch(Colour.RED, (byte) 3), 3, Direction.COUNTERCLOCKWISE,
            Colour.RED).isPresent());
    }

    @Test
    public void positionOfFindsPiecesOnBothPathKindsAndAbsentOtherwise()
    {
        Piece onPath = new Piece(Colour.RED, (byte) 1);
        Piece onStretch = new Piece(Colour.BLUE, (byte) 2);
        Piece inBase = new Piece(Colour.GREEN, (byte) 3);
        Piece finished = new Piece(Colour.YELLOW, (byte) 4);

        board.place(onPath, new StandardPath((byte) 7));
        board.place(onStretch, new HomeStretch(Colour.BLUE, (byte) 4));
        board.place(finished, new Home());

        assertEquals(new StandardPath((byte) 7), board.positionOf(onPath).get());
        assertEquals(new HomeStretch(Colour.BLUE, (byte) 4), board.positionOf(onStretch).get());
        assertFalse(board.positionOf(inBase).isPresent());
        // Home is not a board cell: finished pieces have no position.
        assertFalse(board.positionOf(finished).isPresent());
    }

    // ---------- M3: positionOf finds blockade members ----------

    @Test
    public void positionOfFindsBlockadeMembers()
    {
        Piece first = new Piece(Colour.RED, (byte) 1);
        Piece second = new Piece(Colour.RED, (byte) 2);
        Piece third = new Piece(Colour.RED, (byte) 3);
        board.place(new com.ludot.model.piece.Blockade(java.util.List.of(first, second)),
            new StandardPath((byte) 40));

        assertEquals(new StandardPath((byte) 40), board.positionOf(first).get());
        assertEquals(new StandardPath((byte) 40), board.positionOf(second).get());
        assertFalse(board.positionOf(third).isPresent());
    }

    @Test
    public void placeAssignsDistinctFormationSequences()
    {
        com.ludot.model.piece.Blockade first = new com.ludot.model.piece.Blockade(java.util.List.of(
            new Piece(Colour.RED, (byte) 1), new Piece(Colour.RED, (byte) 2)));
        com.ludot.model.piece.Blockade second = new com.ludot.model.piece.Blockade(java.util.List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));

        board.place(first, new StandardPath((byte) 4));
        board.place(second, new StandardPath((byte) 30));

        assertEquals(1, first.formationSequence());
        assertEquals(2, second.formationSequence());
    }

    @Test
    public void isAtHomeTracksPlaceAndClear()
    {
        Piece finished = new Piece(Colour.RED, (byte) 1);
        Piece onBoard = new Piece(Colour.RED, (byte) 2);

        assertFalse(board.isAtHome(finished));

        board.place(finished, new Home());
        assertTrue(board.isAtHome(finished));
        assertFalse(board.isAtHome(onBoard));

        board.place(onBoard, new StandardPath((byte) 3));
        assertFalse(board.isAtHome(onBoard));

        board.clear(new Home());
        assertFalse(board.isAtHome(finished));
    }
}
