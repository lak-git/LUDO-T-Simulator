package com.ludot.model.board;


import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Movable;
import com.ludot.model.position.BoardPosition;

// Adds mutation
public interface Board extends ROBoard
{
    void place(Movable movable, BoardPosition position);

    void clear(BoardPosition position);

    void updateMysteryCell(MysteryCell mysteryCell);
}
