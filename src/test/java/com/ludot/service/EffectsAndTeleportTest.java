package com.ludot.service;

import static com.ludot.service.TurnResolutionTestSupport.FakePlayer;
import static com.ludot.service.TurnResolutionTestSupport.FakeValidator;
import static com.ludot.service.TurnResolutionTestSupport.legal;
import static com.ludot.service.TurnResolutionTestSupport.realService;
import static com.ludot.service.TurnResolutionTestSupport.serviceWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.effect.Briefing;
import com.ludot.model.effect.Energized;
import com.ludot.model.effect.Normal;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.position.StandardPath;
import com.ludot.service.result.TurnOutcome;
import com.ludot.utils.random.DefaultRNG;


public class EffectsAndTeleportTest
{
    private final FourPlayerBoard board = new FourPlayerBoard();

    @Test
    public void briefingTripleThreeReleasesThePieceToBase()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.setDirection(Direction.CLOCKWISE);
        r1.applyEffect(new Briefing());
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new NoLegalMove(), List.of(r1));
        LudoTurnResolutionService service = serviceWith(new FakeValidator(legal()));

        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        assertTrue(service.resolveTurn(red, (byte) 3, board, new Player[] { red })
            .briefingReleased().contains(r1));

        // The piece is fully reset and off the board.
        assertTrue(board.positionOf(r1).isEmpty());
        assertTrue(r1.state() instanceof Normal);
        assertNull(r1.direction());
    }

    @Test
    public void nonThreeRollResetsTheBriefingCounter()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.setDirection(Direction.CLOCKWISE);
        r1.applyEffect(new Briefing());
        board.place(r1, new StandardPath((byte) 10));
        FakePlayer red = new FakePlayer(Colour.RED, new NoLegalMove(), List.of(r1));
        LudoTurnResolutionService service = serviceWith(new FakeValidator(legal()));

        // 3, 3, then a 4 resets the counter; the last roll of the four-turn
        // window (3) can only reach a count of 2: never released early. The
        // briefing then expires normally.
        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        assertTrue(service.resolveTurn(red, (byte) 4, board, new Player[] { red })
            .briefingReleased().isEmpty());
        assertTrue(board.positionOf(r1).isPresent());

        assertTrue(service.resolveTurn(red, (byte) 3, board, new Player[] { red })
            .briefingReleased().isEmpty());
        // The piece never left the board; the briefing expired via the ordinary
        // four-turn countdown, not via an early release.
        assertTrue(board.positionOf(r1).isPresent());
        assertTrue(r1.state() instanceof Normal);
    }

    @Test
    public void effectCountdownTicksAtEndOfOwnerTurnExceptTheEffectRecipient()
    {
        // Real pipeline: R1 lands on the mystery cell at 13 and teleports to
        // BETA (seed 6 -> briefing). R2 carries an Energized that must tick.
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.setDirection(Direction.CLOCKWISE);
        Piece r2 = new Piece(Colour.RED, (byte) 2);
        r2.setDirection(Direction.CLOCKWISE);
        r2.applyEffect(new Energized());
        board.place(r1, new StandardPath((byte) 10));
        board.place(r2, new StandardPath((byte) 30));
        board.setMysteryCell(new MysteryCell(new StandardPath((byte) 13), (byte) 4));

        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 3), List.of(r1, r2));
        LudoTurnResolutionService service = realService(
            new LudoMysteryCellService(new DefaultRNG(6L)));

        // Turn 1: R1 lands on the mystery cell -> teleports to Beta with a
        // briefing that must NOT tick this turn (stays at 4). R2's Energized
        // ticks to 3.
        TurnOutcome first = service.resolveTurn(red, (byte) 3, board, new Player[] { red });
        assertTrue(first.teleport().isPresent());
        assertTrue(first.teleport().get().statusApplied().isPresent());
        assertTrue(r1.state() instanceof Briefing);
        assertEquals(4, ((Briefing) r1.state()).turnsRemaining());
        assertTrue(r2.state() instanceof Energized);

        // Turns 2-4: R2's Energized ticks 3 -> 2 -> 1 -> Normal; R1's briefing
        // ticks 4 -> 3 -> 2 -> 1 (still briefing after turn 4).
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        assertTrue(r2.state() instanceof Normal);
        assertTrue(r1.state() instanceof Briefing);

        // Turn 5: the briefing expires.
        service.resolveTurn(red, (byte) 2, board, new Player[] { red });
        assertTrue(r1.state() instanceof Normal);
    }

    @Test
    public void teleportCaptureSetsBonusRoll()
    {
        Piece r1 = new Piece(Colour.RED, (byte) 1);
        r1.setDirection(Direction.CLOCKWISE);
        Piece victim = new Piece(Colour.GREEN, (byte) 1);
        victim.setDirection(Direction.CLOCKWISE);
        board.place(r1, new StandardPath((byte) 10));
        board.place(victim, board.xCellFor(Colour.RED)); // red X = 26
        board.setMysteryCell(new MysteryCell(new StandardPath((byte) 13), (byte) 4));

        FakePlayer red = new FakePlayer(Colour.RED, new AdvancePiece(r1, (byte) 3), List.of(r1));
        LudoTurnResolutionService service = realService(
            new LudoMysteryCellService(new DefaultRNG(2L))); // X

        TurnOutcome outcome = service.resolveTurn(red, (byte) 3, board, new Player[] { red });

        assertTrue(outcome.teleport().isPresent());
        assertTrue(outcome.teleport().get().capturedVictim().isPresent());
        assertSame(victim, outcome.teleport().get().capturedVictim().get());
        assertTrue(outcome.bonusRoll());
        assertTrue(board.positionOf(victim).isEmpty());
        assertEquals(1, r1.captureCount());
    }
}
