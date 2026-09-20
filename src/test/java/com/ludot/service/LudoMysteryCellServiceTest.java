package com.ludot.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.effect.Briefing;
import com.ludot.model.effect.Energized;
import com.ludot.model.effect.Normal;
import com.ludot.model.effect.Sick;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.utils.random.DefaultRNG;


/**
 * Case list (M4 spec section 14 items 1-2):
 * <ol>
 * <li>No spawn before two rounds from the first standard-path piece; spawn at
 *     the second round boundary.</li>
 * <li>The clock only starts when a piece occupies a standard-path cell
 *     (home-stretch pieces do not count).</li>
 * <li>Empty-cell-only spawn (RNG hits an occupied cell first, lands on an
 *     empty one).</li>
 * <li>No-consecutive-same-cell: the respawn draw hits lastSpawn and retries.</li>
 * <li>Decrement + respawn after four rounds; respawn excludes lastSpawn.</li>
 * <li>No active cell in the spawnedThisRound result when nothing spawned.</li>
 * <li>Teleport resolution for each of the six targets (seeded RNG):
 *     destination placed / block formed / blockade joined / opponent captured /
 *     opponent blockade cancels; BASE is a full T-9 reset; the teleport never
 *     changes approachPassCount; Gamma CW flips direction; Gamma CCW hops to
 *     Beta with a briefing.</li>
 * </ol>
 */
public class LudoMysteryCellServiceTest
{
    private static Piece piece(Colour colour, byte index, Direction direction)
    {
        Piece piece = new Piece(colour, index);
        piece.setDirection(direction);
        return piece;
    }

    private static FourPlayerBoard boardWithRedAt(int cell)
    {
        FourPlayerBoard board = new FourPlayerBoard();
        board.place(piece(Colour.RED, (byte) 1, Direction.CLOCKWISE), new StandardPath((byte) cell));
        return board;
    }

    /** A board whose active mystery cell is at {@code cell} (the piece is NOT placed). */
    private static FourPlayerBoard boardWithMysteryAt(int cell)
    {
        FourPlayerBoard board = new FourPlayerBoard();
        board.setMysteryCell(new MysteryCell(new StandardPath((byte) cell), (byte) 4));
        return board;
    }

    /** Advances the clock one round and returns the spawn produced by that round. */
    private static Optional<MysteryCell> advance(LudoMysteryCellService service, FourPlayerBoard board)
    {
        service.advanceClock(board);
        return service.spawnedThisRound();
    }

    // ---------------------------------------------------------------- T-10 clock

    @Test
    public void noSpawnBeforeTwoRoundsFromFirstStandardPathPieceThenSpawnAtTheSecondBoundary()
    {
        FourPlayerBoard board = boardWithRedAt(10);
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(1L));

        // Round 1: the clock starts (a piece is on the path); no spawn yet.
        assertTrue(advance(service, board).isEmpty());
        assertNull(board.currentMysteryCell());

        // Round 2: the two-round delay has passed -> first spawn.
        Optional<MysteryCell> spawned = advance(service, board);
        assertTrue(spawned.isPresent());
        assertEquals(4, spawned.get().roundsRemaining());
        assertEquals(spawned.get(), board.currentMysteryCell());
    }

    @Test
    public void clockDoesNotStartWhileNoPieceOccupiesAStandardPathCell()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(1L));

        // Empty board: nothing happens.
        assertTrue(advance(service, board).isEmpty());
        assertTrue(advance(service, board).isEmpty());

        // A home-stretch piece does not start the clock either.
        Piece stretchPiece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(stretchPiece, new HomeStretch(Colour.RED, (byte) 0));
        assertTrue(advance(service, board).isEmpty());
        assertTrue(advance(service, board).isEmpty());
        assertNull(board.currentMysteryCell());

        // Only a standard-path piece starts the clock: two more rounds, then spawn.
        Piece ringPiece = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        board.place(ringPiece, new StandardPath((byte) 10));
        assertTrue(advance(service, board).isEmpty());
        assertTrue(advance(service, board).isPresent());
    }

    @Test
    public void spawnSkipsOccupiedCellsAndLandsOnAnEmptyOne()
    {
        FourPlayerBoard board = boardWithRedAt(10);
        // Seed 4510: first draw 10 (occupied by red -> retry), second draw 3 (empty).
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(4510L));

        advance(service, board); // clock starts
        Optional<MysteryCell> spawned = advance(service, board);

        assertTrue(spawned.isPresent());
        assertEquals(new StandardPath((byte) 3), spawned.get().position());
        assertEquals(spawned.get(), board.currentMysteryCell());
    }

    @Test
    public void decrementRespawnAfterFourRoundsAndNoConsecutiveSameCell()
    {
        FourPlayerBoard board = boardWithRedAt(10);
        // Seed 94421: first spawn draw 5; the respawn draw hits 5 again (excluded,
        // consecutive rule) and retries with 7.
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(94421L));

        advance(service, board); // round 1: clock starts
        Optional<MysteryCell> spawned = advance(service, board); // round 2: spawn at 5
        assertTrue(spawned.isPresent());
        assertEquals(new StandardPath((byte) 5), spawned.get().position());
        assertEquals(4, spawned.get().roundsRemaining());

        // Rounds 3-5: decrement, no spawn, no result.
        for (byte expectedRemaining : new byte[] { 3, 2, 1 })
        {
            assertTrue(advance(service, board).isEmpty());
            assertEquals(new StandardPath((byte) 5), board.currentMysteryCell().position());
            assertEquals(expectedRemaining, board.currentMysteryCell().roundsRemaining());
        }

        // Round 6: expiry respawns; the same-cell draw (5) is rejected and 7 is used.
        Optional<MysteryCell> respawned = advance(service, board);
        assertTrue(respawned.isPresent());
        assertEquals(new StandardPath((byte) 7), respawned.get().position());
        assertEquals(4, respawned.get().roundsRemaining());
        assertEquals(respawned.get(), board.currentMysteryCell());
    }

    @Test
    public void noActiveCellInTheResultWhenNothingSpawned()
    {
        FourPlayerBoard board = boardWithRedAt(10);
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(1L));

        assertTrue(advance(service, board).isEmpty()); // round 1
        assertTrue(advance(service, board).isPresent()); // round 2: spawn
        // Round 3: only a decrement; the result must stay empty.
        assertTrue(advance(service, board).isEmpty());
        assertTrue(advance(service, board).isEmpty());
        assertTrue(advance(service, board).isEmpty());
    }

    // ------------------------------------------------------- T-11..T-15 teleports

    @Test
    public void teleportToXPlacesThePieceOnItsOwnXCell()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(2L)); // X

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.X), outcome.targets());
        assertTrue(outcome.finalPosition().isPresent());
        assertEquals(board.xCellFor(Colour.RED), outcome.finalPosition().get());
        assertTrue(outcome.statusApplied().isEmpty());
        assertFalse(outcome.directionFlipped());
        assertFalse(outcome.triggeredReset());
        assertTrue(outcome.capturedVictim().isEmpty());
        // The piece moved off the mystery cell onto X.
        assertTrue(board.occupantAt(new StandardPath((byte) 10)).isEmpty());
        assertSame(piece, board.occupantAt(board.xCellFor(Colour.RED)).orElse(null));
    }

    @Test
    public void teleportToApproachPlacesThePieceOnItsApproachCell()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(5L)); // APPROACH

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.APPROACH), outcome.targets());
        assertEquals(board.approachCellFor(Colour.RED), outcome.finalPosition().get());
        assertTrue(outcome.statusApplied().isEmpty());
        assertFalse(outcome.triggeredReset());
    }

    @Test
    public void teleportToAlphaEnergizes()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(12L)); // ALPHA + Energized

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.ALPHA), outcome.targets());
        assertEquals(new StandardPath((byte) 37), outcome.finalPosition().get());
        assertTrue(outcome.statusApplied().isPresent());
        assertTrue(outcome.statusApplied().get() instanceof Energized);
        assertTrue(piece.state() instanceof Energized);
        assertSame(piece, board.occupantAt(new StandardPath((byte) 37)).orElse(null));
    }

    @Test
    public void teleportToAlphaSickens()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(0L)); // ALPHA + Sick

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.ALPHA), outcome.targets());
        assertEquals(new StandardPath((byte) 37), outcome.finalPosition().get());
        assertTrue(outcome.statusApplied().get() instanceof Sick);
        assertTrue(piece.state() instanceof Sick);
    }

    @Test
    public void teleportToBetaAppliesBriefing()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(6L)); // BETA

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.BETA), outcome.targets());
        assertEquals(new StandardPath((byte) 19), outcome.finalPosition().get());
        assertTrue(outcome.statusApplied().get() instanceof Briefing);
        assertTrue(piece.state() instanceof Briefing);
        assertFalse(piece.state().canMove());
    }

    @Test
    public void teleportToBaseIsAFullT9Reset()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.recordCapture();
        piece.incrementApproachPassCount();
        piece.incrementApproachPassCount();
        piece.applyEffect(new Energized());
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(1L)); // BASE

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.BASE), outcome.targets());
        assertTrue(outcome.finalPosition().isEmpty());
        assertTrue(outcome.triggeredReset());
        assertTrue(outcome.statusApplied().isEmpty());
        assertFalse(outcome.directionFlipped());
        // Full T-9 reset: direction null, capture 0, pass count 0, Normal, off board.
        assertNull(piece.direction());
        assertEquals(0, piece.captureCount());
        assertEquals(0, piece.approachPassCount());
        assertTrue(piece.state() instanceof Normal);
        assertTrue(board.positionOf(piece).isEmpty());
        assertTrue(board.occupantAt(new StandardPath((byte) 10)).isEmpty());
    }

    @Test
    public void teleportToGammaFlipsAClockwisePiece()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(3L)); // GAMMA

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.GAMMA), outcome.targets());
        assertEquals(new StandardPath((byte) 0), outcome.finalPosition().get());
        assertTrue(outcome.directionFlipped());
        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());
        assertTrue(outcome.statusApplied().isEmpty());
    }

    @Test
    public void teleportToGammaForACounterclockwisePieceHopsToBetaWithBriefing()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.COUNTERCLOCKWISE);
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(3L)); // GAMMA

        TeleportOutcome outcome = service.resolveLanding(piece, board);

        assertEquals(List.of(Teleportation.GAMMA, Teleportation.BETA), outcome.targets());
        assertEquals(new StandardPath((byte) 19), outcome.finalPosition().get());
        assertFalse(outcome.directionFlipped());
        assertEquals(Direction.COUNTERCLOCKWISE, piece.direction());
        assertTrue(outcome.statusApplied().get() instanceof Briefing);
        assertSame(piece, board.occupantAt(new StandardPath((byte) 19)).orElse(null));
    }

    // ----------------------------------------------------------- landing variants

    @Test
    public void landingOnOwnSinglePieceFormsABlockade()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece ownOnX = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        board.place(mover, new StandardPath((byte) 10));
        board.place(ownOnX, board.xCellFor(Colour.RED));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(2L)); // X

        TeleportOutcome outcome = service.resolveLanding(mover, board);

        assertEquals(List.of(Teleportation.X), outcome.targets());
        Movable occupant = board.occupantAt(board.xCellFor(Colour.RED)).orElseThrow();
        assertTrue(occupant instanceof Blockade);
        Blockade blockade = (Blockade) occupant;
        assertEquals(2, blockade.size());
        assertTrue(blockade.contains(ownOnX));
        assertTrue(blockade.contains(mover));
    }

    @Test
    public void landingOnOwnBlockadeJoinsIt()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece first = piece(Colour.RED, (byte) 2, Direction.CLOCKWISE);
        Piece second = piece(Colour.RED, (byte) 3, Direction.CLOCKWISE);
        Blockade ownBlockade = new Blockade(List.of(first, second));
        board.place(mover, new StandardPath((byte) 10));
        board.place(ownBlockade, board.xCellFor(Colour.RED));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(2L)); // X

        TeleportOutcome outcome = service.resolveLanding(mover, board);

        assertEquals(List.of(Teleportation.X), outcome.targets());
        assertEquals(3, ownBlockade.size());
        assertTrue(ownBlockade.contains(mover));
        assertSame(ownBlockade, board.occupantAt(board.xCellFor(Colour.RED)).orElse(null));
    }

    @Test
    public void landingOnOpponentSinglePieceCapturesIt()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Piece victim = piece(Colour.GREEN, (byte) 1, Direction.CLOCKWISE);
        victim.recordCapture();
        board.place(mover, new StandardPath((byte) 10));
        board.place(victim, board.xCellFor(Colour.RED));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(2L)); // X

        TeleportOutcome outcome = service.resolveLanding(mover, board);

        assertEquals(List.of(Teleportation.X), outcome.targets());
        assertEquals(board.xCellFor(Colour.RED), outcome.finalPosition().get());
        assertTrue(outcome.capturedVictim().isPresent());
        assertSame(victim, outcome.capturedVictim().get());
        // The victim is fully reset and off the board; the mover captured.
        assertNull(victim.direction());
        assertEquals(0, victim.captureCount());
        assertTrue(board.positionOf(victim).isEmpty());
        assertEquals(1, mover.captureCount());
        assertSame(mover, board.occupantAt(board.xCellFor(Colour.RED)).orElse(null));
    }

    @Test
    public void landingOnOpponentBlockadeCancelsTheWholeTeleport()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece mover = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        Blockade opponentBlockade = new Blockade(List.of(
            piece(Colour.GREEN, (byte) 1, Direction.CLOCKWISE),
            piece(Colour.GREEN, (byte) 2, Direction.CLOCKWISE)));
        board.place(mover, new StandardPath((byte) 10));
        board.place(opponentBlockade, board.xCellFor(Colour.RED));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(2L)); // X

        TeleportOutcome outcome = service.resolveLanding(mover, board);

        assertTrue(outcome.targets().isEmpty());
        assertTrue(outcome.finalPosition().isEmpty());
        assertTrue(outcome.statusApplied().isEmpty());
        assertTrue(outcome.capturedVictim().isEmpty());
        // Board unchanged: the piece is still on the mystery cell, the blockade intact.
        assertSame(mover, board.occupantAt(new StandardPath((byte) 10)).orElse(null));
        assertSame(opponentBlockade, board.occupantAt(board.xCellFor(Colour.RED)).orElse(null));
        assertEquals(2, opponentBlockade.size());
    }

    @Test
    public void teleportNeverChangesApproachPassCount()
    {
        FourPlayerBoard board = boardWithMysteryAt(10);
        Piece piece = piece(Colour.RED, (byte) 1, Direction.CLOCKWISE);
        piece.incrementApproachPassCount();
        piece.incrementApproachPassCount();
        board.place(piece, new StandardPath((byte) 10));
        LudoMysteryCellService service = new LudoMysteryCellService(new DefaultRNG(12L)); // ALPHA

        service.resolveLanding(piece, board);

        assertEquals(2, piece.approachPassCount());
    }
}
