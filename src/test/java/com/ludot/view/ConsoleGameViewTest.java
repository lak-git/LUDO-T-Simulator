package com.ludot.view;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceBlockedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceStatus;
import com.ludot.view.observer.PlayerAnnouncedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundStatusEvent;


public class ConsoleGameViewTest
{
    private ByteArrayOutputStream buffer;
    private ConsoleGameView view;

    @Before
    public void setUp()
    {
        buffer = new ByteArrayOutputStream();
        view = new ConsoleGameView(new PrintStream(buffer, true, StandardCharsets.UTF_8));
    }

    private String output()
    {
        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test
    public void playerAnnouncedEventPrintsTheExactLine()
    {
        view.onEvent(new PlayerAnnouncedEvent(Colour.RED));

        assertEquals("The red player has four (04) pieces named R1, R2, R3, and R4.\n", output());
    }

    @Test
    public void rollOffRollEventPrintsOneCombinedLine()
    {
        view.onEvent(new RollOffRollEvent(List.of(Colour.RED, Colour.GREEN, Colour.BLUE),
            List.of((byte) 3, (byte) 5, (byte) 2)));

        assertEquals("red rolls 3 green rolls 5 blue rolls 2\n", output());
    }

    @Test
    public void rollOffResultEventPrintsWinnerAndRotationOrder()
    {
        view.onEvent(new RollOffResultEvent(Colour.YELLOW,
            List.of(Colour.YELLOW, Colour.BLUE, Colour.RED, Colour.GREEN)));

        assertEquals("yellow player has the highest roll and will begin the game. "
            + "The order of a single round is yellow, blue, red, and green.\n", output());
    }

    @Test
    public void diceRolledEventPrintsTheRoll()
    {
        view.onEvent(new DiceRolledEvent(Colour.GREEN, (byte) 5));

        assertEquals("green player rolled 5.\n", output());
    }

    @Test
    public void pieceMovedToStartEventPrintsMoveAndCounts()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        view.onEvent(new PieceMovedToStartEvent(Colour.RED, piece, 1, 3));

        assertEquals("red player moves piece R1 to the starting point.\n"
            + "red player now has 1/4 on pieces on the board and 3/4 pieces on the base.\n", output());
    }

    @Test
    public void pieceAdvancedEventPrintsFromToUnitsAndDirection()
    {
        Piece piece = new Piece(Colour.RED, (byte) 2);
        view.onEvent(new PieceAdvancedEvent(Colour.RED, piece, new StandardPath((byte) 10),
            new HomeStretch(Colour.RED, (byte) 1), (byte) 3, Direction.CLOCKWISE));

        assertEquals("red moves piece R2 from location 10 to redhomepath1 by 3 units in clockwise direction.\n",
            output());
    }

    @Test
    public void pieceBlockedEventPrintsBothLinesWhenPieceAndBlockerKnown()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        Piece blocker = new Piece(Colour.GREEN, (byte) 2);
        view.onEvent(new PieceBlockedEvent(Colour.RED, piece, new StandardPath((byte) 10),
            new StandardPath((byte) 13), blocker));

        assertEquals("red piece R1 is blocked from moving from 10 to 13 by green piece G2.\n"
            + "red does not have other pieces in the board to move instead of the blocked piece. "
            + "Ignoring the throw and moving on to the next player.\n", output());
    }

    @Test
    public void pieceBlockedEventPrintsBaseToXWhenABaseExitIsBlocked()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 2);
        Piece blocker = new Piece(Colour.BLUE, (byte) 1);
        view.onEvent(new PieceBlockedEvent(Colour.BLUE, piece, new Base(),
            new StandardPath((byte) 13), blocker));

        assertEquals("blue piece B2 is blocked from moving from Base to 13 by blue piece B1.\n"
            + "blue does not have other pieces in the board to move instead of the blocked piece. "
            + "Ignoring the throw and moving on to the next player.\n", output());
    }

    @Test
    public void pieceBlockedEventPrintsOnlyTheIgnoreLineWhenNoPiece()
    {
        view.onEvent(new PieceBlockedEvent(Colour.RED, null, null, null, null));

        assertEquals("red does not have other pieces in the board to move instead of the blocked piece. "
            + "Ignoring the throw and moving on to the next player.\n", output());
    }

    @Test
    public void pieceCapturedEventPrintsCaptureAndCapturedColourCounts()
    {
        Piece capturer = new Piece(Colour.RED, (byte) 1);
        Piece captured = new Piece(Colour.GREEN, (byte) 2);
        view.onEvent(new PieceCapturedEvent(Colour.RED, capturer, Colour.GREEN, captured,
            new StandardPath((byte) 13), 2, 2));

        assertEquals("red piece R1 lands on square 13, captures green piece G2, and returns it to the base.\n"
            + "green player now has 2/4 on pieces on the board and 2/4 pieces on the base.\n", output());
    }

    @Test
    public void roundStatusEventPrintsHeaderAndPieceLocations()
    {
        List<PieceStatus> statuses = List.of(
            new PieceStatus(Colour.RED, new Piece(Colour.RED, (byte) 1), new Base()),
            new PieceStatus(Colour.RED, new Piece(Colour.RED, (byte) 2), new StandardPath((byte) 7)),
            new PieceStatus(Colour.RED, new Piece(Colour.RED, (byte) 3), new HomeStretch(Colour.RED, (byte) 2)),
            new PieceStatus(Colour.RED, new Piece(Colour.RED, (byte) 4), new Home()));
        view.onEvent(new RoundStatusEvent(1, statuses));

        assertEquals("============================ Location of pieces red ============================\n"
            + "Piece R1 -> Base.\n"
            + "Piece R2 -> 7.\n"
            + "Piece R3 -> redhomepath2.\n"
            + "Piece R4 -> Home.\n", output());
    }

    @Test
    public void playerWonEventPrintsTheWin()
    {
        view.onEvent(new PlayerWonEvent(Colour.BLUE));

        assertEquals("blue player wins!!!\n", output());
    }
}
