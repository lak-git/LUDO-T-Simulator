package com.ludot.model.player.rule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.player.strategy.BlueStrategy;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;


public class CyclicPieceSelectionRuleTest
{
    private static List<Piece> bluePieces()
    {
        List<Piece> pieces = List.of(
            new Piece(Colour.BLUE, (byte) 1),
            new Piece(Colour.BLUE, (byte) 2),
            new Piece(Colour.BLUE, (byte) 3),
            new Piece(Colour.BLUE, (byte) 4));
        pieces.forEach(piece -> piece.changeDirection(Direction.CLOCKWISE));
        return pieces;
    }

    @Test
    public void rotatesThroughPiecesAndTreatsBlockadeMembersAsMovable()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = bluePieces();
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(pieces.get(1), new StandardPath((byte) 24));
        board.place(pieces.get(2), new StandardPath((byte) 27));
        // B4 stays in base (roll is not a six).

        Player player = new AIPlayer(Colour.BLUE, pieces, new BlueStrategy());
        CyclicPieceSelectionRule rule = new CyclicPieceSelectionRule();

        // Turn 1: B1 (10 -> 13), cursor advances to B2's slot.
        PlayerAction first = rule.apply(new TurnContext((byte) 3, player, board));
        assertEquals(new AdvancePiece(pieces.get(0), (byte) 3), first);

        // Turn 2: B2 lands on own B3 -> block formation (legal in M3).
        PlayerAction second = rule.apply(new TurnContext((byte) 3, player, board));
        assertEquals(new AdvancePiece(pieces.get(1), (byte) 3), second);

        // Turn 3: B3's slot is up; its move (27 -> 30) is a legal advance.
        PlayerAction third = rule.apply(new TurnContext((byte) 3, player, board));
        assertEquals(new AdvancePiece(pieces.get(2), (byte) 3), third);

        // Turn 4: B4 unmovable; wraps around to B1 (13 -> 16).
        PlayerAction fourth = rule.apply(new TurnContext((byte) 3, player, board));
        assertEquals(new AdvancePiece(pieces.get(0), (byte) 3), fourth);
    }

    @Test
    public void returnsNoLegalMoveWhenNothingIsMovableAndExitsBaseOnASixNext()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = bluePieces();
        // B1 in the stretch overshoots on any roll >= 2; the rest are in base.
        board.place(pieces.get(0), new HomeStretch(Colour.BLUE, (byte) 4));

        Player player = new AIPlayer(Colour.BLUE, pieces, new BlueStrategy());
        CyclicPieceSelectionRule rule = new CyclicPieceSelectionRule();

        PlayerAction blocked = rule.apply(new TurnContext((byte) 3, player, board));
        assertTrue(blocked instanceof NoLegalMove);

        // Cursor was not advanced: the next scan starts at B1 again, then exits B2.
        PlayerAction exit = rule.apply(new TurnContext((byte) 6, player, board));
        assertEquals(new MoveFrombase(pieces.get(1)), exit);
    }

    @Test
    public void constructorInitialIndexStartsTheScanAtThatSlot()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = bluePieces();

        Player player = new AIPlayer(Colour.BLUE, pieces, new BlueStrategy());
        CyclicPieceSelectionRule rule = new CyclicPieceSelectionRule((byte) 2);

        // Scanning from slot 2 (B3): B3 exits on the six, not B1.
        PlayerAction exit = rule.apply(new TurnContext((byte) 6, player, board));
        assertEquals(new MoveFrombase(pieces.get(2)), exit);
        assertSame(pieces.get(2), ((MoveFrombase) exit).piece());
    }

    @Test
    public void aPieceLandingOnAnOpponentBlockadeIsNotMovable()
    {
        FourPlayerBoard board = new FourPlayerBoard();
        List<Piece> pieces = bluePieces();
        board.place(pieces.get(0), new StandardPath((byte) 10));
        board.place(new Blockade(List.of(new Piece(Colour.RED, (byte) 1), new Piece(Colour.RED, (byte) 2))),
            new StandardPath((byte) 13));
        // Blue 13 is blocked by red's blockade: no blue move possible on roll 3.
        board.place(pieces.get(1), new StandardPath((byte) 40));

        Player player = new AIPlayer(Colour.BLUE, pieces, new BlueStrategy());
        CyclicPieceSelectionRule rule = new CyclicPieceSelectionRule();

        PlayerAction action = rule.apply(new TurnContext((byte) 3, player, board));

        // B1 (10 -> 13) lands exactly on the blockade: skipped; B2 (40 -> 43) moves.
        assertEquals(new AdvancePiece(pieces.get(1), (byte) 3), action);
    }
}
