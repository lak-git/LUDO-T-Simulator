package com.ludot.model.piece;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.ludot.config.enums.Direction;


public final class Blockade implements Movable
{
    // Join order is preserved: index 0 is the FIRST-joined occupant. The
    // first-joined piece is the one left behind on a forced break (T-6).
    private final List<Piece> occupants;
    private Direction direction;
    private byte formationSequence;


    public Blockade(List<Piece> occupants)
    {
        this.occupants = new ArrayList<>(occupants);
        this.direction = null;
        this.formationSequence = 0;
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

    public byte formationSequence()
    {
        return formationSequence;
    }

    /** Appends a piece at the end of the join order (public: call sites live in the service layer). */
    public void addOccupant(Piece piece)
    {
        occupants.add(piece);
    }

    /** Removes a piece from the join order (public: call sites live in the service layer). */
    public void removeOccupant(Piece piece)
    {
        occupants.remove(piece);
    }

    /** Assigned by the board when the blockade is first placed (growth preserves it). */
    public void setFormationSequence(byte formationSequence)
    {
        this.formationSequence = formationSequence;
    }

    public boolean contains(Piece piece)
    {
        return occupants.contains(piece);
    }
}
