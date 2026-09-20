package com.ludot.service;

import static com.ludot.service.TurnResolutionTestSupport.FakePlayer;
import static com.ludot.service.TurnResolutionTestSupport.FakeValidator;
import static com.ludot.service.TurnResolutionTestSupport.endgameRoster;
import static com.ludot.service.TurnResolutionTestSupport.legal;
import static com.ludot.service.TurnResolutionTestSupport.serviceWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.Home;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.TurnOutcome;


public class HomeGateBufferTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();

    @Test
    public void homeGateBufferCountsConsecutiveTurnsAndOpensAtTheThreshold()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.setDirection(Direction.CLOCKWISE);
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 2), List.of(r1));
        Player[] players = endgameRoster(board, red);

        FakeValidator validator = new FakeValidator(legal());
        LudoTurnResolutionService service = serviceWith(validator);

        TurnOutcome first = service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome second = service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome third = service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome fourth = service.resolveTurn(red, (byte) 2, board, players);

        // homeGateOpened is true ONLY on the turn the buffer crosses the threshold.
        assertFalse(first.homeGateOpened());
        assertFalse(second.homeGateOpened());
        assertTrue(third.homeGateOpened());
        assertFalse(fourth.homeGateOpened());
        // The validator receives the gate closed on turns 1-2, open from turn 3 on.
        assertEquals(List.of(false, false, true, true), validator.gateHistory);
    }

    @Test
    public void homeGateBufferResetsWhenAnOpponentPieceIsOnTheBoard()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.setDirection(Direction.CLOCKWISE);
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 2), List.of(r1));
        Player[] players = endgameRoster(board, red);

        FakeValidator validator = new FakeValidator(legal());
        LudoTurnResolutionService service = serviceWith(validator);

        // Turn 1: all others home -> buffer 1, gate still closed.
        assertFalse(service.resolveTurn(red, (byte) 2, board, players).homeGateOpened());

        // A blue piece leaves Home for the ring: the condition fails from now on.
        board.clear(new Home());
        Piece blueLeaver = players[3].pieces().get(3);
        blueLeaver.setDirection(Direction.CLOCKWISE);
        board.place(blueLeaver, new StandardPath((byte) 5));

        for (int turn = 0; turn < 4; turn++)
        {
            assertFalse(service.resolveTurn(red, (byte) 2, board, players).homeGateOpened());
        }
        // The buffer keeps resetting to 0: the validator saw the gate closed
        // on every one of the five turns.
        assertEquals(List.of(false, false, false, false, false), validator.gateHistory);
    }

    @Test
    public void homeGateBufferIsTrackedPerPlayer()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        board.place(r1, new Home());
        FakePlayer red = new FakePlayer(Colour.RED, new NoLegalMove(), List.of(r1));
        Player[] players = endgameRoster(board, red);
        FakePlayer green = (FakePlayer) players[1];

        LudoTurnResolutionService service = serviceWith(new FakeValidator(legal()));

        service.resolveTurn(red, (byte) 2, board, players);
        service.resolveTurn(red, (byte) 2, board, players);
        TurnOutcome redThird = service.resolveTurn(red, (byte) 2, board, players);
        // Green's buffer is separate: its first qualifying turn is only number 1.
        TurnOutcome greenFirst = service.resolveTurn(green, (byte) 2, board, players);

        assertTrue(redThird.homeGateOpened());
        assertFalse(greenFirst.homeGateOpened());
    }
}
