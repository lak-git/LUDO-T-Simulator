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
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
        pieces.forEach(piece -> piece.changeDirection(Direction.CLOCKWISE));
        return pieces;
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

    @Test
    public void onlyNeedyModeExcludesPiecesThatAlreadyCaptured()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 (already captured) could capture green@14 (green is 25 from its home);
        // R2 (needy) could capture yellow@10 (yellow is 42 from its home).
        board.place(pieces.get(0), new StandardPath((byte) 11));
        board.place(pieces.get(1), new StandardPath((byte) 7));
        pieces.get(0).recordCapture();
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 14));
        board.place(new Piece(Colour.YELLOW, (byte) 1), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        CaptureFirstRule needy = new CaptureFirstRule(true);
        assertTrue(needy.isApplicable(context));
        // Only the needy R2 may capture: yellow@10 is its target.
        assertSame(pieces.get(1), ((AdvancePiece) needy.apply(context)).piece());

        CaptureFirstRule any = new CaptureFirstRule(false);
        assertTrue(any.isApplicable(context));
        // In any-capture mode green@14 (25 from home) beats yellow@10 (42 from home).
        assertSame(pieces.get(0), ((AdvancePiece) any.apply(context)).piece());
    }

    @Test
    public void blockadeMembersAreNotCaptureCandidates()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1+R2 blockaded at 10; an opponent sits at 13 (reachable only by breaking).
        board.place(new com.ludot.model.piece.Blockade(List.of(pieces.get(0), pieces.get(1))),
            new StandardPath((byte) 10));
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 13));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertFalse(new CaptureFirstRule().isApplicable(context));
    }

    @Test
    public void sickPieceIsACaptureCandidateOnlyWhenItsAdjustedMoveCaptures()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 is sick: roll 5 -> 2 cells -> 10+2 = 12, where green sits.
        pieces.get(0).applyEffect(new com.ludot.model.effect.Sick());
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 12));
        // R2 could move 5 to 15 (no capture).
        board.place(pieces.get(1), new StandardPath((byte) 40));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 5, player, board);

        CaptureFirstRule rule = new CaptureFirstRule();
        assertTrue(rule.isApplicable(context));
        // The prediction uses the ADJUSTED steps: only R1's 2-cell move captures.
        assertSame(pieces.get(0), ((AdvancePiece) rule.apply(context)).piece());
    }

    @Test
    public void energizedPieceUsesItsDoubledStepsForCapturePrediction()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 energized: roll 3 -> 6 cells -> 10+6 = 16, where green sits.
        pieces.get(0).applyEffect(new com.ludot.model.effect.Energized());
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(new Piece(Colour.GREEN, (byte) 1), new StandardPath((byte) 16));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        CaptureFirstRule rule = new CaptureFirstRule();
        assertTrue(rule.isApplicable(context));
        assertSame(pieces.get(0), ((AdvancePiece) rule.apply(context)).piece());
    }
}
