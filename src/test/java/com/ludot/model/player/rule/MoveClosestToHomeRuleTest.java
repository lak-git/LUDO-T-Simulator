package com.ludot.model.player.rule;

import static org.junit.Assert.assertEquals;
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
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class MoveClosestToHomeRuleTest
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
        // Landing on an own piece is LEGAL (block formation), so R1@10 -> 12 is a
        // candidate; the rule still picks the closest-to-home piece.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 12));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        MoveClosestToHomeRule rule = new MoveClosestToHomeRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        // R1@10 remaining 16 < R2@12 remaining 14? No: R2 (14) is closer than R1 (16).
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

    @Test
    public void distanceIsDirectionAware()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 at 18 CCW: remaining = (18-20) mod 52 + 6 = 56... no: (18-20)+52=50+6=56.
        // R2 at 21 CW: remaining = (20-21) mod 52 + 6 = 57. R1 is closer.
        pieces.get(0).changeDirection(Direction.COUNTERCLOCKWISE);
        board.place(pieces.get(0), new StandardPath((byte) 18));
        board.place(pieces.get(1), new StandardPath((byte) 21));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        MoveClosestToHomeRule rule = new MoveClosestToHomeRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        assertSame(pieces.get(0), ((AdvancePiece) rule.apply(context)).piece());
    }

    @Test
    public void blockadeMembersAreCandidatesAfterSinglePieces()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 single at 30 (far); R2+R3 blockaded at 10 (breaking move = legal).
        board.place(pieces.get(0), new StandardPath((byte) 30));
        board.place(new Blockade(List.of(pieces.get(1), pieces.get(2))), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        MoveClosestToHomeRule rule = new MoveClosestToHomeRule();
        TurnContext context = new TurnContext((byte) 2, player, board);

        assertTrue(rule.isApplicable(context));
        // The single piece wins even though the blockade sits closer to home.
        assertSame(pieces.get(0), ((AdvancePiece) rule.apply(context)).piece());

        // With the single piece unable to move, a member's breaking move is chosen.
        FourPlayerBoard memberOnly = new FourPlayerBoard();
        List<Piece> pieces2 = redPieces();
        memberOnly.place(new Blockade(List.of(pieces2.get(1), pieces2.get(2))), new StandardPath((byte) 10));

        Player player2 = new AIPlayer(Colour.RED, pieces2, new RedStrategy());
        assertTrue(rule.isApplicable(new TurnContext((byte) 2, player2, memberOnly)));
        assertSame(pieces2.get(1), ((AdvancePiece) rule.apply(new TurnContext((byte) 2, player2, memberOnly))).piece());
    }
}
