package com.ludot.model.board;

import com.ludot.model.board.Board;
import com.ludot.model.board.cell.Cell;


public class FourPlayerBoard implements Board
{
    public final Cell[] cells;

    public FourPlayerBoard(Cell[] cells) {
        this.cells = cells;
    }
}
