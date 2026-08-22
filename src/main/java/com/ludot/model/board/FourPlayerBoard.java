package com.ludot.model.board;

import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.cell.Cell;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Movable;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class FourPlayerBoard implements Board
{
    private final Cell[] standardCells;
    private final Cell[][] homeStretchCells;
    private MysteryCell mysteryCell;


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

        this.mysteryCell = null;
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
        switch (position)
        {
            case StandardPath p -> standardCells[p.cellIndex()].place(movable);
            case HomeStretch hs -> homeStretchCells[hs.colour().ordinal()][hs.offset()].place(movable);
            // Base and Home are not board cells; occupancy there is not tracked.
            case Base b -> { }
            case Home h -> { }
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
            case Home h -> { }
        }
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
    public void updateMysteryCell(MysteryCell mysteryCell)
    {
        this.mysteryCell = mysteryCell;
    }
}
