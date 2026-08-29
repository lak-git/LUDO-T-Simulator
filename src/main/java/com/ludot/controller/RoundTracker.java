package com.ludot.controller;

import java.util.ArrayList;
import java.util.List;
import com.ludot.config.enums.Colour;


public class RoundTracker
{
    private int roundNumber;
    private List<Colour> rotationOrder;


    public RoundTracker()
    {
        this.roundNumber = 0;
        this.rotationOrder = new ArrayList<>();
    }

    public void setRotationOrder(List<Colour> rotationOrder)
    {
        this.rotationOrder = List.copyOf(rotationOrder);
    }

    public List<Colour> rotationOrder()
    {
        return rotationOrder;
    }

    public int roundNumber()
    {
        return roundNumber;
    }

    public void roundCompleted()
    {
        roundNumber++;
    }
}
