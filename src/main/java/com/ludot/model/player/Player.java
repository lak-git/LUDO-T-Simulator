package com.ludot.model.player;

import java.util.List;
import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;


public interface Player
{
    Colour colour();

    List<Piece> pieces();
}
