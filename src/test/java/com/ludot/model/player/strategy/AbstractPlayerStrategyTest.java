package com.ludot.model.player.strategy;

import static org.junit.Assert.assertEquals;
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
        List<Piece> pieces = List.of(
            new Piece(Colour.RED, (byte) 1),
            new Piece(Colour.RED, (byte) 2),
            new Piece(Colour.RED, (byte) 3),
            new Piece(Colour.RED, (byte) 4));
        pieces.forEach(piece -> piece.changeDirection(Direction.CLOCKWISE));
        return pieces;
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

    @Test
    public void fallbackTakesPartialMovesAfterFullMoves()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 (10 -> 12 with roll 2) would land exactly on a green blockade; no
        // full move anywhere, but R2 (20 -> 24) passes... use a path block instead:
        // R1 at 10, roll 4: 11..13 walk, green blockade at 12 -> partial to 11.
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(new Blockade(List.of(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2))),
            new StandardPath((byte) 12));
        board.place(pieces.get(1), new StandardPath((byte) 30));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        // R2's 4-move (30 -> 34) is fully legal, so it wins over R1's partial.
        PlayerAction action = player.decide(new TurnContext((byte) 4, player, board));
        assertEquals(new AdvancePiece(pieces.get(1), (byte) 4), action);

        // Remove R2: now R1's partial (to 11) is the only move.
        FourPlayerBoard partialOnly = new FourPlayerBoard();
        List<Piece> pieces2 = redPieces();
        partialOnly.place(pieces2.get(0), new StandardPath((byte) 10));
        partialOnly.place(new Blockade(List.of(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2))),
            new StandardPath((byte) 12));

        Player player2 = new AIPlayer(Colour.RED, pieces2, new FallbackOnlyStrategy());
        PlayerAction partial = player2.decide(new TurnContext((byte) 4, player2, partialOnly));
        assertEquals(new AdvancePiece(pieces2.get(0), (byte) 4), partial);
    }

    @Test
    public void fallbackDeprioritizesBlockadeMembers()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 single at 30 (legal move); R2+R3 blockaded at 10 (breaking move legal).
        board.place(pieces.get(0), new StandardPath((byte) 30));
        board.place(new Blockade(List.of(pieces.get(1), pieces.get(2))), new StandardPath((byte) 10));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        // The single piece wins over the breaking move despite the higher index.
        PlayerAction action = player.decide(new TurnContext((byte) 2, player, board));
        assertEquals(new AdvancePiece(pieces.get(0), (byte) 2), action);
    }

    @Test
    public void fallbackSkipsABriefingPiece()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 is briefed (cannot move); R2 has a legal advance.
        pieces.get(0).applyEffect(new com.ludot.model.effect.Briefing());
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 30));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        PlayerAction action = player.decide(new TurnContext((byte) 2, player, board));
        assertEquals(new AdvancePiece(pieces.get(1), (byte) 2), action);
    }

    @Test
    public void fallbackSkipsAPieceWhoseAdjustedRollIsZero()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = redPieces();
        // R1 is sick: roll 1 -> 0 cells (unmovable); R2 has a legal advance.
        pieces.get(0).applyEffect(new com.ludot.model.effect.Sick());
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 30));

        Player player = new AIPlayer(Colour.RED, pieces, new FallbackOnlyStrategy());

        PlayerAction action = player.decide(new TurnContext((byte) 1, player, board));
        assertEquals(new AdvancePiece(pieces.get(1), (byte) 1), action);
    }
}
