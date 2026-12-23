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
    private Optional<MysteryCell> spawnedThisRound;


    public LudoMysteryCellService(RNG rng)
    {
        this.rng = rng;
        this.clockStarted = false;
        this.roundsSinceClockStart = 0;
        this.lastSpawn = null;
        this.spawnedThisRound = Optional.empty();
    }

    // --------------------------------------------------------------- T-10 clock

    @Override
    public void advanceClock(Board board)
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

        // 3 + 4. Decrement the active cell (respawn on expiry), else the first
        // spawn once the two-round delay has passed.
        spawnedThisRound = tickActiveCell(board);
        if (spawnedThisRound.isEmpty())
        {
            spawnedThisRound = maybeSpawn(board);
        }
    }

    @Override
    public Optional<MysteryCell> spawnedThisRound()
    {
        return spawnedThisRound;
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
     * Decrements the active cell; on expiry respawns immediately. Returns the
     * respawned cell when one happened this tick, otherwise empty.
     */
    private Optional<MysteryCell> tickActiveCell(Board board)
    {
        MysteryCell current = board.currentMysteryCell();
        if (current == null)
        {
            return Optional.empty();
        }
        byte remaining = (byte) (current.roundsRemaining() - 1);
        if (remaining <= 0)
        {
            return spawn(board);
        }
        board.setMysteryCell(new MysteryCell(current.position(), remaining));
        return Optional.empty();
    }    /** Executes a landing from a single source cell (base or a normal cell). */


    /** The first spawn comes two rounds after the clock started; nothing otherwise. */
    private Optional<MysteryCell> maybeSpawn(Board board)
    {
        if (roundsSinceClockStart == MysteryCellConstants.SPAWN_DELAY_ROUNDS)
        {
            return spawn(board);
        }
        return Optional.empty();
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
            StandardPath position = new StandardPath(
                (byte) rng.nextIntBounded(BoardConstants.STANDARD_PATH_LENGTH)
            );
            if (board.occupantAt(position).isPresent())
            {
                continue;
            }
            if (lastSpawn != null && position.equals(lastSpawn))
            {
                continue;
            }
            MysteryCell cell = new MysteryCell(position, MysteryCellConstants.LIFESPAN_ROUNDS);
            board.setMysteryCell(cell);
            lastSpawn = position;
            return Optional.of(cell);
        }
        return Optional.empty();
    }

    // ------------------------------------------------------- T-11..T-15 landing

    @Override
    public TeleportOutcome resolveLanding(Piece piece, Board board)
    {
        // Command/query exception: this mutates the board and returns the outcome
        // report the engine needs to publish events — the report is a log, not a query.
        // The single target draw happens FIRST (seeded tests pin the RNG order).
        Teleportation target = Teleportation.values()[rng.nextIntBounded(Teleportation.values().length)];
        return switch (target)
        {
            case BASE -> teleportToBase(piece, board);
            case X -> teleportToX(piece, board);
            case APPROACH -> teleportToApproach(piece, board);
            case ALPHA -> teleportToAlpha(piece, board);
            case BETA -> teleportToBeta(piece, board);
            case GAMMA -> teleportToGamma(piece, board);
        };
    }

    private static TeleportOutcome teleportToBase(Piece piece, Board board)
    {
        // Additional_Context #6: teleporting to Base is a FULL T-9 reset.
        removePieceFromCurrentCell(piece, board);
        piece.resetToBase();
        // finalPosition stays empty: the view prints "Base" from triggeredReset.
        return new TeleportOutcome(
            List.of(Teleportation.BASE), Optional.empty(), Optional.empty(),
            false, true, Optional.empty()
        );
    }

    private static TeleportOutcome teleportToX(Piece piece, Board board)
    {
        Landing landing = landAt(piece, board.xCellFor(piece.colour), board);
        if (landing.aborted())
        {
            return TeleportOutcome.cancelled();
        }
        return new TeleportOutcome(
            List.of(Teleportation.X), Optional.ofNullable(landing.position()),
            Optional.empty(), false, false, landing.captured()
        );
    }

    private static TeleportOutcome teleportToApproach(Piece piece, Board board)
    {
        Landing landing = landAt(piece, board.approachCellFor(piece.colour), board);
        if (landing.aborted())
        {
            return TeleportOutcome.cancelled();
        }
        return new TeleportOutcome(
            List.of(Teleportation.APPROACH), Optional.ofNullable(landing.position()),
            Optional.empty(), false, false, landing.captured()
        );
    }

    private TeleportOutcome teleportToAlpha(Piece piece, Board board)
    {
        Landing landing = landAt(
            piece, MysteryCellConstants.destination(MysteryCellConstants.ALPHA_OFFSET), board
        );
        if (landing.aborted())
        {
            return TeleportOutcome.cancelled();
        }
        // T-12: Alpha's aura energises or sickens the piece (50/50).
        EffectState effect = rng.nextIntBounded(2) == 0 ? new Energized() : new Sick();
        piece.applyEffect(effect);
        return new TeleportOutcome(
            List.of(Teleportation.ALPHA), Optional.ofNullable(landing.position()),
            Optional.of(effect), false, false, landing.captured()
        );
    }

    private static TeleportOutcome teleportToBeta(Piece piece, Board board)
    {
        Landing landing = landAt(piece,
            MysteryCellConstants.destination(MysteryCellConstants.BETA_OFFSET), board);
        if (landing.aborted())
        {
            return TeleportOutcome.cancelled();
        }
        // T-13: briefing blocks movement for the next four owner rolls.
        piece.applyEffect(new Briefing());
        return new TeleportOutcome(
            List.of(Teleportation.BETA), Optional.ofNullable(landing.position()),
            Optional.of(new Briefing()), false, false, landing.captured()
        );
    }

    private static TeleportOutcome teleportToGamma(Piece piece, Board board)
    {
        if (piece.direction() == Direction.CLOCKWISE)
        {
            // T-14: a clockwise piece flips to counterclockwise.
            Landing landing = landAt(piece,
                MysteryCellConstants.destination(MysteryCellConstants.GAMMA_OFFSET), board);
            if (landing.aborted())
            {
                return TeleportOutcome.cancelled();
            }
            piece.flipDirection();
            return new TeleportOutcome(
                List.of(Teleportation.GAMMA), Optional.ofNullable(landing.position()),
                Optional.empty(), true, false, landing.captured()
            );
        }
        // T-14: a counterclockwise piece hops Gamma -> Beta and gets briefed.
        List<Teleportation> targets = new ArrayList<>();
        Landing hopOne = landAt(
            piece, MysteryCellConstants.destination(MysteryCellConstants.GAMMA_OFFSET), board
        );
        if (hopOne.aborted())
        {
            return TeleportOutcome.cancelled();
        }
        targets.add(Teleportation.GAMMA);
        BoardPosition finalPosition = hopOne.position();
        Optional<Piece> capturedVictim = hopOne.captured();

        Landing hopTwo = landAt(
            piece, MysteryCellConstants.destination(MysteryCellConstants.BETA_OFFSET), board
        );
        if (hopTwo.aborted())
        {
            // INTERPRETATION (flagged): an opponent blockade on Beta keeps
            // the piece at Gamma and skips the briefing.
            return new TeleportOutcome(
                targets, Optional.ofNullable(finalPosition), Optional.empty(),
                false, false, capturedVictim
            );
        }
        targets.add(Teleportation.BETA);
        piece.applyEffect(new Briefing());
        return new TeleportOutcome(
            targets, Optional.ofNullable(hopTwo.position()), Optional.of(new Briefing()),
            false, false, hopTwo.captured()
        );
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
