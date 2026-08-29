package com.ludot.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.constant.MysteryCellConstants;
import com.ludot.config.enums.Direction;
import com.ludot.config.enums.Teleportation;
import com.ludot.model.board.Board;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.effect.Briefing;
import com.ludot.model.effect.EffectState;
import com.ludot.model.effect.Energized;
import com.ludot.model.effect.Sick;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.utils.random.RNG;


/**
 * T-10 spawn clock + T-11..T-15 landing resolution. The clock state is owned
 * entirely here (one service instance per game): it starts once a piece
 * occupies a standard-path cell, spawns the first cell two rounds later, and
 * respawns on expiry, never twice in a row on the same cell. resolveLanding
 * mutates the board directly — the turn service guarantees the piece just
 * landed on the active mystery cell and is still there.
 */
public class LudoMysteryCellService implements MysteryCellService
{
    private static final int SPAWN_RETRY_LIMIT = 10;

    private final RNG rng;
    private boolean clockStarted;
    private byte roundsSinceClockStart;
    private BoardPosition lastSpawn;


    public LudoMysteryCellService(RNG rng)
    {
        this.rng = rng;
        this.clockStarted = false;
        this.roundsSinceClockStart = 0;
        this.lastSpawn = null;
    }

    // --------------------------------------------------------------- T-10 clock

    @Override
    public Optional<MysteryCell> onRoundElapsed(Board board)
    {
        // 1. The clock starts once a piece occupies a standard-path cell.
        if (!clockStarted && anyPieceOnStandardPath(board))
        {
            clockStarted = true;
            roundsSinceClockStart = 0;
        }
        // 2. Every round after the clock started counts.
        if (clockStarted)
        {
            roundsSinceClockStart++;
        }

        // 3. Decrement the active cell; on expiry respawn immediately.
        MysteryCell current = board.currentMysteryCell();
        if (current != null)
        {
            byte remaining = (byte) (current.roundsRemaining() - 1);
            if (remaining <= 0)
            {
                return spawn(board);
            }
            board.updateMysteryCell(new MysteryCell(current.position(), remaining));
            return Optional.empty();
        }

        // 4. The first spawn comes two rounds after the clock started.
        if (roundsSinceClockStart == MysteryCellConstants.SPAWN_DELAY_ROUNDS)
        {
            return spawn(board);
        }
        // 5. Nothing spawned this round.
        return Optional.empty();
    }

    /** True when any standard-path cell holds a piece (blockade members count). */
    private static boolean anyPieceOnStandardPath(Board board)
    {
        for (byte i = 0; i < BoardConstants.STANDARD_PATH_LENGTH; i++)
        {
            if (board.occupantAt(new StandardPath(i)).isPresent())
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Draws a uniform-random, EMPTY standard-path cell that is not the previous
     * spawn (no consecutive repeats, T-10), retrying a bounded number of times.
     * Returns the spawned cell; when no cell qualifies nothing is updated and
     * the result is empty.
     */
    private Optional<MysteryCell> spawn(Board board)
    {
        for (int attempt = 0; attempt < SPAWN_RETRY_LIMIT; attempt++)
        {
            StandardPath position =
                new StandardPath((byte) rng.nextIntBounded(BoardConstants.STANDARD_PATH_LENGTH));
            if (board.occupantAt(position).isPresent())
            {
                continue;
            }
            if (lastSpawn != null && position.equals(lastSpawn))
            {
                continue;
            }
            MysteryCell cell = new MysteryCell(position, MysteryCellConstants.LIFESPAN_ROUNDS);
            board.updateMysteryCell(cell);
            lastSpawn = position;
            return Optional.of(cell);
        }
        return Optional.empty();
    }

    // ------------------------------------------------------- T-11..T-15 landing

    @Override
    public TeleportOutcome resolveLanding(Piece piece, Board board)
    {
        Teleportation target = Teleportation.values()[rng.nextIntBounded(Teleportation.values().length)];

        List<Teleportation> targets = new ArrayList<>();
        Optional<EffectState> statusApplied = Optional.empty();
        boolean directionFlipped = false;
        boolean triggeredReset = false;
        Optional<Piece> capturedVictim = Optional.empty();
        BoardPosition finalPosition = null;

        switch (target)
        {
            case BASE ->
            {
                // Additional_Context #6: teleporting to Base is a FULL T-9 reset.
                removePieceFromCurrentCell(piece, board);
                piece.resetToBase();
                triggeredReset = true;
                targets.add(Teleportation.BASE);
                // finalPosition stays null: the view prints "Base" from triggeredReset.
            }
            case X ->
            {
                Landing landing = landAt(piece, board.xCellFor(piece.colour), board);
                if (landing.aborted())
                {
                    return cancelledTeleport();
                }
                finalPosition = landing.position();
                capturedVictim = landing.captured();
                targets.add(Teleportation.X);
            }
            case APPROACH ->
            {
                Landing landing = landAt(piece, board.approachCellFor(piece.colour), board);
                if (landing.aborted())
                {
                    return cancelledTeleport();
                }
                finalPosition = landing.position();
                capturedVictim = landing.captured();
                targets.add(Teleportation.APPROACH);
            }
            case ALPHA ->
            {
                Landing landing = landAt(piece,
                    MysteryCellConstants.destination(MysteryCellConstants.ALPHA_OFFSET), board);
                if (landing.aborted())
                {
                    return cancelledTeleport();
                }
                finalPosition = landing.position();
                capturedVictim = landing.captured();
                // T-12: Alpha's aura energises or sickens the piece (50/50).
                EffectState effect = rng.nextIntBounded(2) == 0 ? new Energized() : new Sick();
                piece.applyEffect(effect);
                statusApplied = Optional.of(effect);
                targets.add(Teleportation.ALPHA);
            }
            case BETA ->
            {
                Landing landing = landAt(piece,
                    MysteryCellConstants.destination(MysteryCellConstants.BETA_OFFSET), board);
                if (landing.aborted())
                {
                    return cancelledTeleport();
                }
                finalPosition = landing.position();
                capturedVictim = landing.captured();
                // T-13: briefing blocks movement for the next four owner rolls.
                piece.applyEffect(new Briefing());
                statusApplied = Optional.of(new Briefing());
                targets.add(Teleportation.BETA);
            }
            case GAMMA ->
            {
                if (piece.direction() == Direction.CLOCKWISE)
                {
                    // T-14: a clockwise piece flips to counterclockwise.
                    Landing landing = landAt(piece,
                        MysteryCellConstants.destination(MysteryCellConstants.GAMMA_OFFSET), board);
                    if (landing.aborted())
                    {
                        return cancelledTeleport();
                    }
                    finalPosition = landing.position();
                    capturedVictim = landing.captured();
                    piece.changeDirection(Direction.COUNTERCLOCKWISE);
                    directionFlipped = true;
                    targets.add(Teleportation.GAMMA);
                }
                else
                {
                    // T-14: a counterclockwise piece hops Gamma -> Beta and gets briefed.
                    Landing hopOne = landAt(piece,
                        MysteryCellConstants.destination(MysteryCellConstants.GAMMA_OFFSET), board);
                    if (hopOne.aborted())
                    {
                        return cancelledTeleport();
                    }
                    finalPosition = hopOne.position();
                    capturedVictim = hopOne.captured();
                    targets.add(Teleportation.GAMMA);

                    Landing hopTwo = landAt(piece,
                        MysteryCellConstants.destination(MysteryCellConstants.BETA_OFFSET), board);
                    if (hopTwo.aborted())
                    {
                        // INTERPRETATION (flagged): an opponent blockade on Beta keeps
                        // the piece at Gamma and skips the briefing.
                        return new TeleportOutcome(targets, Optional.ofNullable(finalPosition),
                            Optional.empty(), false, false, capturedVictim);
                    }
                    finalPosition = hopTwo.position();
                    capturedVictim = hopTwo.captured();
                    targets.add(Teleportation.BETA);
                    piece.applyEffect(new Briefing());
                    statusApplied = Optional.of(new Briefing());
                }
            }
        }

        return new TeleportOutcome(targets, Optional.ofNullable(finalPosition), statusApplied,
            directionFlipped, triggeredReset, capturedVictim);
    }

    private static TeleportOutcome cancelledTeleport()
    {
        return new TeleportOutcome(List.of(), Optional.empty(), Optional.empty(),
            false, false, Optional.empty());
    }

    private record Landing(boolean aborted, BoardPosition position, Optional<Piece> captured)
    {
        static final Landing ABORTED = new Landing(true, null, Optional.empty());
    }

    /**
     * The landing resolution for the teleported piece at destination D,
     * mirroring the executor's single-piece semantics:
     * empty -> placed; own single -> block formed; own blockade -> joined;
     * opponent single -> captured (T-9 reset + capture count);
     * opponent blockade -> ABORTED (no teleport, board untouched).
     */
    private static Landing landAt(Piece piece, BoardPosition destination, Board board)
    {
        // The piece already sits at the destination (the mystery cell IS the
        // target cell, e.g. X): nothing to move.
        Optional<BoardPosition> current = board.positionOf(piece);
        if (current.isPresent() && current.get().equals(destination))
        {
            return new Landing(false, destination, Optional.empty());
        }

        // Check the destination BEFORE touching the board: an opponent blockade
        // there cancels the whole teleport and the mystery cell stays occupied.
        Optional<Movable> occupant = board.occupantAt(destination);
        if (occupant.isPresent() && occupant.get() instanceof Blockade blockade
            && blockade.occupants().get(0).colour != piece.colour)
        {
            return Landing.ABORTED;
        }

        // Remove the piece from its current cell (the mystery cell on the first
        // hop; it may sit inside a blockade on a second hop).
        removePieceFromCurrentCell(piece, board);

        if (occupant.isEmpty())
        {
            board.place(piece, destination);
            return new Landing(false, destination, Optional.empty());
        }
        Movable landedOn = occupant.get();
        if (landedOn instanceof Piece own && own.colour == piece.colour && own != piece)
        {
            // Block formation (existing piece first, mover second — executor order).
            board.clear(destination);
            board.place(new Blockade(List.of(own, piece)), destination);
            return new Landing(false, destination, Optional.empty());
        }
        if (landedOn instanceof Blockade ownBlockade
            && ownBlockade.occupants().get(0).colour == piece.colour)
        {
            ownBlockade.addOccupant(piece);
            return new Landing(false, destination, Optional.empty());
        }
        // Opponent single piece: capture.
        Piece victim = (Piece) landedOn;
        victim.resetToBase();
        board.clear(destination);
        board.place(piece, destination);
        piece.recordCapture();
        return new Landing(false, destination, Optional.of(victim));
    }

    /** Removes the piece from its current cell, fixing the cell's occupant. */
    private static void removePieceFromCurrentCell(Piece piece, Board board)
    {
        Optional<BoardPosition> cell = board.positionOf(piece);
        if (cell.isEmpty())
        {
            return;
        }
        Movable occupant = board.occupantAt(cell.get()).orElse(null);
        if (occupant instanceof Blockade blockade && blockade.contains(piece))
        {
            blockade.removeOccupant(piece);
            board.clear(cell.get());
            if (blockade.size() == 1)
            {
                board.place(blockade.occupants().get(0), cell.get());
            }
            else
            {
                board.place(blockade, cell.get());
            }
        }
        else
        {
            board.clear(cell.get());
        }
    }
}
