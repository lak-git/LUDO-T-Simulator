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
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class MoveClosestToHomeRuleTest
{
    private static List<Piece> redPieces()
    {
        return List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
    }

    @Test
    public void movesThePieceWithSmallestRemainingDistanceToHome()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1@10 -> 16 remaining; R2@30 -> 48 remaining.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 30));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        MoveClosestToHomeRule rule = new MoveClosestToHomeRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertEquals(new AdvancePiece(pieces.get(0), (byte) 2), action);
    }

    @Test
    public void ownPieceOnDestinationExcludesThatPiece()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1@10 would land on own R2@12 -> excluded; R2@12 -> 14 is chosen.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 12));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        MoveClosestToHomeRule rule = new MoveClosestToHomeRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertSame(pieces.get(1), ((AdvancePiece) action).piece());
    }

    @Test
    public void notApplicableWhenNoPieceHasALegalAdvance()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // HS4 + 2 overshoots Home: no legal advance.
        board.place(pieces.get(0), new HomeStretch(Colour.RED, (byte) 4));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertFalse(new MoveClosestToHomeRule().isApplicable(context));
    }
}
