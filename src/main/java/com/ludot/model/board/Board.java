package com.ludot.model.board;


import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Movable;
import com.ludot.model.position.BoardPosition;

/**
 * The mutation half of the board surface: {@link ROBoard} is the read-only view
 * strategies and prediction code depend on; this interface adds the write
 * operations only the service layer may call.
 */
public interface Board extends ROBoard
{
    void place(Movable movable, BoardPosition position);

    void clear(BoardPosition position);

    void setMysteryCell(MysteryCell mysteryCell);
}
