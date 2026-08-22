package com.ludot.model.position;

import com.ludot.config.enums.Colour;


public record HomeStretch(Colour colour, byte offset) implements BoardPosition
{
    public HomeStretch {}
}
