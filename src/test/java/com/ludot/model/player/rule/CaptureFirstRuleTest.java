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
import com.ludot.model.position.StandardPath;


public class CaptureFirstRuleTest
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
    public void targetsTheOpponentClosestToItsOwnHome()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 can capture green@10; R2 can capture yellow@30.
        board.place(pieces.get(0), new StandardPath((byte) 8));
        board.place(pieces.get(1), new StandardPath((byte) 28));
        Piece green = new Piece(Colour.GREEN, (byte) 1);
        Piece yellow = new Piece(Colour.YELLOW, (byte) 1);
        board.place(green, new StandardPath((byte) 10));
        board.place(yellow, new StandardPath((byte) 30));

        // Green@10 remaining = (33-10)+6 = 29; yellow@30 = (46-30)+6 = 22:
        // yellow is closer to its home, so R2 is chosen despite R1's lower index.
        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        CaptureFirstRule rule = new CaptureFirstRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertEquals(new AdvancePiece(pieces.get(1), (byte) 2), action);
    }

    @Test
    public void tiesResolveByCapturerIndexThenTargetIndex()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // Both targets are 29 cells from their own homes; the tie falls to the
        // lower capturer index (R1 over R2).
        board.place(pieces.get(0), new StandardPath((byte) 8));
        board.place(pieces.get(1), new StandardPath((byte) 21));
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 10));
        board.place(new Piece(Colour.YELLOW, (byte) 1), new StandardPath((byte) 23));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        CaptureFirstRule rule = new CaptureFirstRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertSame(pieces.get(0), ((AdvancePiece) action).piece());
    }

    @Test
    public void notApplicableWhenNoCaptureIsPossible()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(pieces.get(0), new StandardPath((byte) 8));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertFalse(new CaptureFirstRule().isApplicable(context));
    }
}
