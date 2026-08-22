package com.ludot.model.piece;

import java.util.Collections;
import java.util.List;
import com.ludot.config.enums.Direction;


public final class Blockade implements Movable
{
    private final List<Piece> occupants;
    private Direction direction;


    public Blockade(List<Piece> occupants)
    {
        this.occupants = List.copyOf(occupants);
        this.direction = null;
    }

    public List<Piece> occupants()
    {
        return Collections.unmodifiableList(occupants);
    }

    public int size()
    {
        return occupants.size();
    }

    public Direction direction()
    {
        return direction;
    }

    public void changeDirection(Direction direction)
    {
        this.direction = direction;
    }
}
