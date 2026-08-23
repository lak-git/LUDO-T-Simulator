package com.ludot.model.player.rule;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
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
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.GreenStrategy;
import com.ludot.model.position.StandardPath;


public class PreferBlockFormationRuleTest
{
    private static List<Piece> greenPieces()
    {
        List<Piece> pieces = List.of(
            new Piece(Colour.GREEN, (byte) 1),
            new Piece(Colour.GREEN, (byte) 2),
            new Piece(Colour.GREEN, (byte) 3),
            new Piece(Colour.GREEN, (byte) 4));
        pieces.forEach(piece -> piece.changeDirection(Direction.CLOCKWISE));
        return pieces;
    }

    @Test
    public void movesTheLowestIndexPieceThatLandsOnAnOwnSinglePiece()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        // G1 (10 -> 13) lands on own G2; G3 (30 -> 33) lands on own G4: G1 wins.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 13));
        board.place(pieces.get(2), new StandardPath((byte) 30));
        board.place(pieces.get(3), new StandardPath((byte) 33));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        PreferBlockFormationRule rule = new PreferBlockFormationRule();
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertSame(pieces.get(0), ((AdvancePiece) action).piece());
    }

    @Test
    public void landingOnAnOwnBlockadeAlsoCounts()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(new Blockade(List.of(pieces.get(1), pieces.get(2))), new StandardPath((byte) 13));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertTrue(new PreferBlockFormationRule().isApplicable(context));
    }

    @Test
    public void notApplicableWhenNoMoveFormsABlock()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        board.place(pieces.get(0), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertFalse(new PreferBlockFormationRule().isApplicable(context));
    }
}
