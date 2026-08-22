package com.ludot.model.board;

import java.util.Optional;
import com.ludot.config.enums.Colour;;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Movable;
import com.ludot.model.position.BoardPosition;


public interface ROBoard
{
    Optional<Movable> occupantAt(BoardPosition position);

    BoardPosition xCellFor(Colour colour);
    
    BoardPosition approachCellFor(Colour colour);
    
    MysteryCell currentMysteryCell();
    
    boolean isEmpty(BoardPosition position);
}
