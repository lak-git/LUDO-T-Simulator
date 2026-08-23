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


public class BlockAvoidanceRuleTest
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
    public void prefersAnAdvanceThatDoesNotFormABlock()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 (10 -> 13) would land on own R2 (block formation); R2 (13 -> 16)
        // would land on own R3 (formation); R3 (16 -> 19) is clean.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 13));
        board.place(pieces.get(2), new StandardPath((byte) 16));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        BlockAvoidanceRule rule = new BlockAvoidanceRule();
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertSame(pieces.get(2), ((AdvancePiece) action).piece());
    }

    @Test
    public void notApplicableWhenEveryMoveWouldFormABlock()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 (10 -> 13) lands on own R2; R2 (13 -> 16) lands on own R3;
        // R3 (16 -> 19) is blocked by a green blockade; R4 is in base.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 13));
        board.place(pieces.get(2), new StandardPath((byte) 16));
        board.place(new com.ludot.model.piece.Blockade(List.of(
                new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2))),
            new StandardPath((byte) 19));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertFalse(new BlockAvoidanceRule().isApplicable(context));
    }

    @Test
    public void blockadeMembersAreNotCandidates()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(new com.ludot.model.piece.Blockade(List.of(pieces.get(0), pieces.get(1))),
            new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.RED, pieces, new RedStrategy());
        TurnContext context = new TurnContext((byte) 3, player, board);

        assertFalse(new BlockAvoidanceRule().isApplicable(context));
    }
}
