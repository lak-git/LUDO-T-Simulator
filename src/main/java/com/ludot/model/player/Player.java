package com.ludot.model.player;

import com.ludot.model.board.Colour;
import com.ludot.model.piece.Piece;


public interface Player
{
    Colour colour();

    List<Piece> pieces();
}
