package com.ludot.model.board.cell;

import java.util.Optional;
import com.ludot.model.piece.Movable;


public class Cell
{
    private Movable occupant;


    public boolean isEmpty()
    {
        return occupant == null;
    }

    public Optional<Movable> occupant()
    {
        return Optional.ofNullable(occupant);
    }

    public void place(Movable movable)
    {
        this.occupant = movable;
    }

    public void clear()
    {
        this.occupant = null;
    }
}
