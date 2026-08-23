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
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.GreenStrategy;
import com.ludot.model.position.StandardPath;


public class BlockadeMoveRuleTest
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
    public void movesABlockadeWhenTheSplitRollIsPositiveAndLegal()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        board.place(new Blockade(List.of(pieces.get(0), pieces.get(1))), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        BlockadeMoveRule rule = new BlockadeMoveRule();
        TurnContext context = new TurnContext((byte) 4, player, board);

        assertTrue(rule.isApplicable(context));
        PlayerAction action = rule.apply(context);
        assertTrue(action instanceof MoveBlockade);
        MoveBlockade move = (MoveBlockade) action;
        assertEquals(2, move.blockade().size());
    }

    @Test
    public void notApplicableWhenTheRollIsTooSmallToMoveTheBlockade()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        board.place(new Blockade(List.of(pieces.get(0), pieces.get(1))), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        TurnContext context = new TurnContext((byte) 1, player, board);

        // 1 / 2 = 0 steps: the block does not move.
        assertFalse(new BlockadeMoveRule().isApplicable(context));
    }

    @Test
    public void notApplicableWhenTheMoveWouldLandOnAnUnequalOpponentBlockade()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        board.place(new Blockade(List.of(pieces.get(0), pieces.get(1))), new StandardPath((byte) 10));
        // Green blockade at 10 moves CCW (approach 33 is far CCW); a red 3-blockade
        // at the landing cell 8 blocks it.
        board.place(new Blockade(List.of(
                new Piece(Colour.RED, (byte) 1), new Piece(Colour.RED, (byte) 2), new Piece(Colour.RED, (byte) 3))),
            new StandardPath((byte) 8));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        TurnContext context = new TurnContext((byte) 4, player, board);

        assertFalse(new BlockadeMoveRule().isApplicable(context));
    }

    @Test
    public void picksTheOldestBlockadeAmongCandidates()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = greenPieces();
        Blockade older = new Blockade(List.of(pieces.get(0), pieces.get(1)));
        board.place(older, new StandardPath((byte) 10));
        Blockade newer = new Blockade(List.of(pieces.get(2), pieces.get(3)));
        board.place(newer, new StandardPath((byte) 20));

        Player player = new AIPlayer(Colour.GREEN, pieces, new GreenStrategy());
        BlockadeMoveRule rule = new BlockadeMoveRule();
        TurnContext context = new TurnContext((byte) 4, player, board);

        assertTrue(rule.isApplicable(context));
        MoveBlockade action = (MoveBlockade) rule.apply(context);
        assertSame(older, action.blockade());
    }
}
