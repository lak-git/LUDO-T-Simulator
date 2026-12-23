package com.ludot.model.player.rule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.position.StandardPath;


public class EmptyBaseOnSixRuleTest
{
    @Test
    public void sixWithPiecesInBaseExitsTheLowestIndexPiece()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
        board.place(pieces.get(2), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        EmptyBaseOnSixRule rule = new EmptyBaseOnSixRule();
        TurnContext context = new TurnContext((byte) 6, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertEquals(new MoveFromBase(pieces.get(0)), action);
        assertSame(pieces.get(0), ((MoveFromBase) action).piece());
    }

    @Test
    public void notApplicableWithoutASix()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 5, player, board);

        assertFalse(new EmptyBaseOnSixRule().isApplicable(context));
    }

    @Test
    public void notApplicableWhenBaseIsEmpty()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
        for (int i = 0; i < pieces.size(); i++)
        {
            board.place(pieces.get(i), new StandardPath((byte) (10 + i * 3)));
        }

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 6, player, board);

        assertFalse(new EmptyBaseOnSixRule().isApplicable(context));
    }

    @Test
    public void notApplicableWhenAnOpponentBlockadeSitsOnX()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
        board.place(new com.ludot.model.piece.Blockade(List.of(
                new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2))),
            board.xCellFor(Colour.RED));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 6, player, board);

        assertFalse(new EmptyBaseOnSixRule().isApplicable(context));
    }
}
