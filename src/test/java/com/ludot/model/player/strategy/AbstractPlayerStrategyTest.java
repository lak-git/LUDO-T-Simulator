package com.ludot.model.player.strategy;

import static org.junit.Assert.assertEquals;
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
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.rule.PriorityRule;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class AbstractPlayerStrategyTest
{
    /** Test seam: a strategy with no priority rules, exercising only the fallback. */
    private static final class FallbackOnlyStrategy extends AbstractPlayerStrategy
    {
        @Override
        protected List<PriorityRule> priorityRules()
        {
            return List.of();
        }
    }

    private static List<Piece> redPieces()
    {
        return List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
    }

    @Test
    public void fallbackAdvancesTheLowestIndexPieceWithALegalMove()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 30));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        PlayerAction action = player.decide(new TurnContext((byte) 2, player, board));

        assertEquals(new AdvancePiece(pieces.get(0), (byte) 2), action);
    }

    @Test
    public void fallbackExitsBaseOnASixWhenNoOnBoardAdvanceIsAvailable()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 in the stretch overshoots on a 6: no advance available.
        board.place(pieces.get(0), new HomeStretch(Colour.RED, (byte) 4));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        PlayerAction action = player.decide(new TurnContext((byte) 6, player, board));

        assertEquals(new MoveFrombase(pieces.get(1)), action);
    }

    @Test
    public void fallbackPrefersOnBoardAdvanceOverBaseExit()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(pieces.get(0), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        PlayerAction action = player.decide(new TurnContext((byte) 6, player, board));

        assertEquals(new AdvancePiece(pieces.get(0), (byte) 6), action);
    }

    @Test
    public void fallbackReturnsNoLegalMoveWhenNothingCanMove()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        board.place(pieces.get(0), new HomeStretch(Colour.RED, (byte) 4));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        PlayerAction action = player.decide(new TurnContext((byte) 3, player, board));

        assertTrue(action instanceof NoLegalMove);
    }
}
