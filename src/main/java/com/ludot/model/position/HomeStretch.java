package com.ludot.model.position;

import com.ludot.config.enums.Color;
import com.ludot.model.position.BoardPosition;


public record HomeStretch(Colour colour, byte offset) implements BoardPosition
{
    public HomeStretch {}
}
