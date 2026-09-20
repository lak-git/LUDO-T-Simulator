package com.ludot.model.board;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.cell.Cell;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class FourPlayerBoard implements Board
{
    private final Cell[] standardCells;
    private final Cell[][] homeStretchCells;
    private final Set<Piece> finishedPieces;
    // Home() carries no piece identity, so clear(Home()) un-finishes the most
    // recently arrived piece (LIFO). No production path in M2 un-finishes a piece.
    private final Deque<Piece> homeArrivalOrder;
    private MysteryCell mysteryCell;
    // Monotonic formation counter: each newly formed blockade gets the next number,
    // so the OLDEST blockade on the board has the smallest formationSequence (T-6).
    private byte nextBlockadeSequence;


    public FourPlayerBoard()
    {
        this.standardCells = new Cell[BoardConstants.STANDARD_PATH_LENGTH];
        for (int i = 0; i < standardCells.length; i++)
        {
            standardCells[i] = new Cell();
        }

        this.homeStretchCells = new Cell[BoardConstants.PLAYER_COUNT][BoardConstants.HOME_STRETCH_LENGTH];
        for (int i = 0; i < homeStretchCells.length; i++)
        {
            for (int j = 0; j < homeStretchCells[i].length; j++)
            {
                homeStretchCells[i][j] = new Cell();
            }
        }

        this.finishedPieces = new HashSet<>();
        this.homeArrivalOrder = new ArrayDeque<>();
        this.mysteryCell = null;
        this.nextBlockadeSequence = 1;
    }

    @Override
    public Optional<Movable> occupantAt(BoardPosition position)
    {
        return switch (position)
        {
            case StandardPath p -> standardCells[p.cellIndex()].occupant();
            case HomeStretch hs -> homeStretchCells[hs.colour().ordinal()][hs.offset()].occupant();
            case Base b -> Optional.empty();
            case Home h -> Optional.empty();
        };
    }

    @Override
    public boolean isEmpty(BoardPosition position)
    {
        return occupantAt(position).isEmpty();
    }

    @Override
    public void place(Movable movable, BoardPosition position)
    {
        // A blockade landing on a cell that already holds a blockade MERGES into
        // the existing one (growth, not new formation): the existing formation
        // sequence is preserved by simply not re-numbering the existing blockade.
        // Assign a fresh sequence only when a blockade is placed on a cell that
        // does not already hold one.
        if (movable instanceof Blockade blockade && blockade.formationSequence() == 0
            && occupantAt(position).orElse(null) instanceof Blockade existing)
        {
            blockade.setFormationSequence(existing.formationSequence());
        }
        else if (movable instanceof Blockade blockade && blockade.formationSequence() == 0)
        {
            blockade.setFormationSequence(nextBlockadeSequence++);
        }

        switch (position)
        {
            case StandardPath p -> standardCells[p.cellIndex()].place(movable);
            case HomeStretch hs -> homeStretchCells[hs.colour().ordinal()][hs.offset()].place(movable);
            case Base b -> { }
            // Home is not a board cell: a piece placed here is removed from the game.
            // A blockade arriving home finishes ALL its members.
            case Home h ->
            {
                if (movable instanceof Piece piece)
                {
                    finishedPieces.add(piece);
                    homeArrivalOrder.addLast(piece);
                }
                else if (movable instanceof Blockade blockade)
                {
                    for (Piece member : blockade.occupants())
                    {
                        finishedPieces.add(member);
                        homeArrivalOrder.addLast(member);
                    }
                }
            }
        }
    }

    @Override
    public void clear(BoardPosition position)
    {
        switch (position)
        {
            case StandardPath p -> standardCells[p.cellIndex()].clear();
            case HomeStretch hs -> homeStretchCells[hs.colour().ordinal()][hs.offset()].clear();
            case Base b -> { }
            case Home h ->
            {
                Piece lastArrived = homeArrivalOrder.pollLast();
                if (lastArrived != null)
                {
                    finishedPieces.remove(lastArrived);
                }
            }
        }
    }

    @Override
    public Optional<BoardPosition> positionOf(Piece piece)
    {
        for (byte i = 0; i < standardCells.length; i++)
        {
            if (holdsPiece(standardCells[i].occupant().orElse(null), piece))
            {
                return Optional.of(new StandardPath(i));
            }
        }
        for (int colour = 0; colour < homeStretchCells.length; colour++)
        {
            for (byte offset = 0; offset < homeStretchCells[colour].length; offset++)
            {
                if (holdsPiece(homeStretchCells[colour][offset].occupant().orElse(null), piece))
                {
                    return Optional.of(new HomeStretch(Colour.values()[colour], offset));
                }
            }
        }
        return Optional.empty();
    }

    /** A piece is a direct cell occupant or a member of the blockade occupying the cell. */
    private static boolean holdsPiece(Movable occupant, Piece piece)
    {
        return occupant == piece || (occupant instanceof Blockade blockade && blockade.contains(piece));
    }

    @Override
    public boolean isAtHome(Piece piece)
    {
        return finishedPieces.contains(piece);
    }

    @Override
    public Optional<BoardPosition> destinationAfter(BoardPosition from, int steps, Direction direction, Colour colour)
    {
        return switch (from)
        {
            case Base b -> Optional.empty();
            case Home h -> Optional.empty();
            case StandardPath p -> destinationAfterStandardPath(p, steps, direction, colour);
            // The home stretch is ONE-WAY (T-7): always toward Home, regardless of direction.
            case HomeStretch hs -> destinationAfterHomeStretch(hs, steps);
        };
    }

    private Optional<BoardPosition> destinationAfterStandardPath(StandardPath from, int steps, Direction direction,
                                                                 Colour colour)
    {
        int i = from.cellIndex();
        int approach = ((StandardPath) xCellFor(colour)).cellIndex() - 6;
        approach = safeMod(approach);

        int distToApproach;
        int target;
        if (direction == Direction.CLOCKWISE)
        {
            distToApproach = safeMod(approach - i);
            target = safeMod(i + steps);
        }
        else
        {
            distToApproach = safeMod(i - approach);
            target = safeMod(i - steps);
        }

        if (steps < distToApproach)
        {
            return Optional.of(new StandardPath((byte) target));
        }
        if (steps == distToApproach)
        {
            // Landing exactly on the approach counts as passing it (Additional_Context #1);
            // the piece is still on a standard-path cell.
            return Optional.of(new StandardPath((byte) approach));
        }
        // steps > distToApproach: continue into the home stretch.
        int remaining = steps - distToApproach - 1;
        if (remaining <= BoardConstants.HOME_STRETCH_LENGTH - 1)
        {
            return Optional.of(new HomeStretch(colour, (byte) remaining));
        }
        if (remaining == BoardConstants.HOME_STRETCH_LENGTH)
        {
            return Optional.of(new Home());
        }
        // Overshooting past Home is an illegal move (Rule 10: exact roll needed).
        return Optional.empty();
    }

    private static int safeMod(int x)
    {
        return ((x % BoardConstants.STANDARD_PATH_LENGTH) + BoardConstants.STANDARD_PATH_LENGTH)
            % BoardConstants.STANDARD_PATH_LENGTH;
    }

    private Optional<BoardPosition> destinationAfterHomeStretch(HomeStretch from, int steps)
    {
        int offset = from.offset() + steps;
        if (offset < BoardConstants.HOME_STRETCH_LENGTH)
        {
            return Optional.of(new HomeStretch(from.colour(), (byte) offset));
        }
        if (offset == BoardConstants.HOME_STRETCH_LENGTH)
        {
            return Optional.of(new Home());
        }
        return Optional.empty();
    }

    @Override
    public BoardPosition xCellFor(Colour colour)
    {
        byte x = switch (colour)
        {
            case YELLOW -> 0;
            case BLUE -> 13;
            case RED -> 26;
            case GREEN -> 39;
        };
        return new StandardPath(x);
    }

    @Override
    public BoardPosition approachCellFor(Colour colour)
    {
        byte x = ((StandardPath) xCellFor(colour)).cellIndex();
        byte approach = (byte) ((x - 6 + BoardConstants.STANDARD_PATH_LENGTH) % BoardConstants.STANDARD_PATH_LENGTH);
        return new StandardPath(approach);
    }

    @Override
    public MysteryCell currentMysteryCell()
    {
        return mysteryCell;
    }

    @Override
    public void setMysteryCell(MysteryCell mysteryCell)
    {
        this.mysteryCell = mysteryCell;
    }
}
