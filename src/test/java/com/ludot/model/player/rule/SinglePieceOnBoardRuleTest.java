package com.ludot.model.player.rule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.position.StandardPath;


public class SinglePieceOnBoardRuleTest
{
    private static List<Piece> redPieces()
    {
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
        pieces.forEach(piece -> piece.changeDirection(Direction.CLOCKWISE));
        return pieces;
    }

    @Test
    public void exitsBaseWhenNoCaptureBySixIsPossible()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 on the board, far from any opponent: no capture by exactly 6.
        board.place(pieces.get(0), new StandardPath((byte) 12));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        SinglePieceOnBoardRule rule = new SinglePieceOnBoardRule();
        TurnContext context = new TurnContext((byte) 6, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertEquals(new MoveFrombase(pieces.get(1)), action);
    }

    @Test
    public void notApplicableWhenACaptureBySixIsPossible()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // Green sits exactly 6 cells ahead of R1: R1 can capture.
        board.place(pieces.get(0), new StandardPath((byte) 12));
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 18));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 6, player, board);

        assertFalse(new SinglePieceOnBoardRule().isApplicable(context));
    }

    @Test
    public void notApplicableWithoutASixOrWithoutPiecesOnBoard()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(pieces.get(0), new StandardPath((byte) 12));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());

        assertFalse(new SinglePieceOnBoardRule().isApplicable(
            new TurnContext((byte) 5, player, board)));

        FourPlayerBoard emptyBoard = new FourPlayerBoard();
        assertFalse(new SinglePieceOnBoardRule().isApplicable(
            new TurnContext((byte) 6, player, emptyBoard)));
    }

    @Test
    public void notApplicableWhenTheXCellHoldsAnOpponentBlockade()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(pieces.get(0), new StandardPath((byte) 12));
        board.place(new Blockade(List.of(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2))),
            board.xCellFor(Colour.RED));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());

        // The exit would be invalid (opponent blockade on X): the rule stays silent.
        assertFalse(new SinglePieceOnBoardRule().isApplicable(
            new TurnContext((byte) 6, player, board)));
    }
}
