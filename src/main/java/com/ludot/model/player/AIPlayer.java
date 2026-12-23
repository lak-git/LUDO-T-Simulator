package com.ludot.model.player;

import java.util.List;
import com.ludot.config.enums.Colour;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.PlayerStrategy;


public class AIPlayer implements Player
{
    private final Colour colour;
    private final List<Piece> pieces;
    private final PlayerStrategy strategy;


    public AIPlayer(Colour colour, List<Piece> pieces, PlayerStrategy strategy)
    {
        this.colour = colour;
        this.pieces = pieces;
        this.strategy = strategy;
    }

    @Override
    public Colour colour()
    {
        return colour;
    }

    @Override
    public List<Piece> pieces()
    {
        return pieces;
    }

    @Override
    public PlayerAction decide(TurnContext context)
    {
        return strategy.decide(context);
    }
}
