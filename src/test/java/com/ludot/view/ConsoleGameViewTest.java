package com.ludot.view;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.Before;
import org.junit.Test;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.Base;
import com.ludot.model.position.Home;
import com.ludot.model.position.HomeStretch;
import com.ludot.model.position.StandardPath;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.BlockadeCapturedEvent;
import com.ludot.view.observer.BlockadeFormedEvent;
import com.ludot.view.observer.BlockadeMovedEvent;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.HomeGateOpenedEvent;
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
    public void pieceAdvancedEventFromTheHomeStretchOmitsTheDirectionClause()
    {
        // The stretch is one-way: the piece's stored ring direction is stale there.
        Piece piece = new Piece(Colour.GREEN, (byte) 3);
        view.onEvent(new PieceAdvancedEvent(Colour.GREEN, piece, new HomeStretch(Colour.GREEN, (byte) 1),
            new HomeStretch(Colour.GREEN, (byte) 3), (byte) 2, Direction.COUNTERCLOCKWISE));

        assertEquals("green moves piece G3 from location greenhomepath1 to greenhomepath3 by 2 units.\n",
            output());
    }

    @Test
    public void pieceAdvancedEventFromHomeOmitsTheDirectionClause()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 1);
        view.onEvent(new PieceAdvancedEvent(Colour.BLUE, piece, new Home(),
            new HomeStretch(Colour.BLUE, (byte) 0), (byte) 1, Direction.CLOCKWISE));

        assertEquals("blue moves piece B1 from location Home to bluehomepath0 by 1 units.\n", output());
    }

    @Test
    public void homeGateOpenedEventPrintsTheExactLine()
    {
        view.onEvent(new HomeGateOpenedEvent(Colour.YELLOW));

        assertEquals("The home gate opens for the yellow player: no opponent pieces remain to capture.\n",
            output());
    }

    @Test
    public void pieceBlockedEventPrintsBothLinesWhenPieceAndBlockerKnown()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        Piece blocker = new Piece(Colour.GREEN, (byte) 2);
        view.onEvent(new PieceBlockedEvent(Colour.RED, piece, new StandardPath((byte) 10),
            new StandardPath((byte) 13), blocker, null));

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
            new StandardPath((byte) 13), blocker, null));

        assertEquals("blue piece B2 is blocked from moving from Base to 13 by blue piece B1.\n"
            + "blue does not have other pieces in the board to move instead of the blocked piece. "
            + "Ignoring the throw and moving on to the next player.\n", output());
    }

    @Test
    public void pieceBlockedEventPrintsOnlyTheIgnoreLineWhenNoPiece()
    {
        view.onEvent(new PieceBlockedEvent(Colour.RED, null, null, null, null, null));

        assertEquals("red does not have other pieces in the board to move instead of the blocked piece. "
            + "Ignoring the throw and moving on to the next player.\n", output());
    }

    @Test
    public void pieceBlockedEventPartialVariantPrintsTheCellBeforeTheBlock()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        Piece blocker = new Piece(Colour.GREEN, (byte) 2);
        view.onEvent(new PieceBlockedEvent(Colour.RED, piece, new StandardPath((byte) 10),
            new StandardPath((byte) 14), blocker, new StandardPath((byte) 13)));

        assertEquals("red piece R1 is blocked from moving from 10 to 14 by green piece G2.\n"
            + "red does not have other pieces in the board to move instead of the blocked piece. "
            + "Moved the piece to square 13 which is the cell before the block.\n", output());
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
        view.onEvent(new RoundStatusEvent(1, statuses, Optional.empty()));

        assertEquals("============================ Location of pieces red ============================\n"
            + "Piece R1 -> Base.\n"
            + "Piece R2 -> 7.\n"
            + "Piece R3 -> redhomepath2.\n"
            + "Piece R4 -> Home.\n", output());
    }

    @Test
    public void roundStatusEventWithMysteryCellPrintsTheMysteryLine()
    {
        List<PieceStatus> statuses = List.of(
            new PieceStatus(Colour.RED, new Piece(Colour.RED, (byte) 1), new StandardPath((byte) 7)));
        view.onEvent(new RoundStatusEvent(2, statuses,
            Optional.of(new MysteryCell(new StandardPath((byte) 12), (byte) 3))));

        assertEquals("============================ Location of pieces red ============================\n"
            + "Piece R1 -> 7.\n"
            + "The mystery cell is at 12 and will be at that location for the next 3 values.\n", output());
    }

    @Test
    public void playerWonEventPrintsTheWin()
    {
        view.onEvent(new PlayerWonEvent(Colour.BLUE));

        assertEquals("blue player wins!!!\n", output());
    }

    // ---------- M3: coin and blockade templates ----------

    @Test
    public void coinTossedEventPrintsTheTossAndDirection()
    {
        view.onEvent(new CoinTossedEvent(Colour.RED, CoinSide.HEADS));

        assertEquals("The coin is flipped by the red player and the result is heads. "
            + "Therefore, the piece moves in the clockwise direction.\n", output());
    }

    @Test
    public void coinTossedEventTailsPrintsCounterclockwise()
    {
        view.onEvent(new CoinTossedEvent(Colour.GREEN, CoinSide.TAILS));

        assertEquals("The coin is flipped by the green player and the result is tails. "
            + "Therefore, the piece moves in the counterclockwise direction.\n", output());
    }

    @Test
    public void blockadeFormedEventJoinsNamesWithAnd()
    {
        Blockade blockade = new Blockade(List.of(new Piece(Colour.RED, (byte) 1), new Piece(Colour.RED, (byte) 2)));
        view.onEvent(new BlockadeFormedEvent(Colour.RED, blockade, new StandardPath((byte) 5)));

        assertEquals("The red player forms a block with pieces R1 and R2 at location 5.\n", output());
    }

    @Test
    public void blockadeFormedEventWithThreePiecesUsesCommasAndAnd()
    {
        Blockade blockade = new Blockade(List.of(
            new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2), new Piece(Colour.GREEN, (byte) 3)));
        view.onEvent(new BlockadeFormedEvent(Colour.GREEN, blockade, new StandardPath((byte) 5)));

        assertEquals("The green player forms a block with pieces G1, G2 and G3 at location 5.\n", output());
    }

    @Test
    public void blockadeMovedEventPrintsTheMoveAndPerOccupantLines()
    {
        Blockade blockade = new Blockade(List.of(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        view.onEvent(new BlockadeMovedEvent(Colour.GREEN, blockade, new StandardPath((byte) 10),
            new StandardPath((byte) 8), (byte) 2, Direction.COUNTERCLOCKWISE));

        assertEquals("green player moves the block from location 10 to 8 by 2 units in counterclockwise direction.\n"
            + "green moves piece G1 from location 10 to 8 by 2 units in counterclockwise direction.\n"
            + "green moves piece G2 from location 10 to 8 by 2 units in counterclockwise direction.\n", output());
    }

    @Test
    public void blockadeCapturedEventPrintsTheBlockCaptureAndCounts()
    {
        Blockade capturer = new Blockade(List.of(new Piece(Colour.RED, (byte) 1), new Piece(Colour.RED, (byte) 2)));
        Blockade captured = new Blockade(List.of(new Piece(Colour.GREEN, (byte) 1), new Piece(Colour.GREEN, (byte) 2)));
        view.onEvent(new BlockadeCapturedEvent(Colour.RED, capturer, Colour.GREEN, captured,
            new StandardPath((byte) 8), 1, 3));

        assertEquals("red player's block captures the green player's block at location 8 "
            + "and returns it to the base.\n"
            + "green player now has 1/4 on pieces on the board and 3/4 pieces on the base.\n", output());
    }

    @Test
    public void blockadeBrokenEventByForcePrintsBreakAndStayerLine()
    {
        Piece stayer = new Piece(Colour.RED, (byte) 1);
        view.onEvent(new BlockadeBrokenEvent(Colour.RED, new StandardPath((byte) 10),
            List.of(new Piece(Colour.RED, (byte) 2)), (byte) 6, true, stayer));

        assertEquals("red player's block at location 10 is broken by force.\n"
            + "Piece R1 remains at location 10.\n", output());
    }

    @Test
    public void blockadeBrokenEventVoluntaryPrintsBreakWithoutByForce()
    {
        Piece stayer = new Piece(Colour.GREEN, (byte) 1);
        view.onEvent(new BlockadeBrokenEvent(Colour.GREEN, new StandardPath((byte) 10),
            List.of(new Piece(Colour.GREEN, (byte) 2)), (byte) 3, false, stayer));

        assertEquals("green player's block at location 10 is broken.\n"
            + "Piece G1 remains at location 10.\n", output());
    }

    // ---------- M4: mystery cell ----------

    @Test
    public void mysteryCellSpawnedEventPrintsTheExactLine()
    {
        view.onEvent(new com.ludot.view.observer.MysteryCellSpawnedEvent(new StandardPath((byte) 7), (byte) 4));

        assertEquals("A mystery cell has spawned in location 7 and will be at this location "
            + "for the next four rounds.\n", output());
    }

    @Test
    public void pieceTeleportedToAlphaWithEnergizedPrintsAllLines()
    {
        Piece piece = new Piece(Colour.RED, (byte) 1);
        view.onEvent(new com.ludot.view.observer.PieceTeleportedEvent(Colour.RED, piece,
            List.of(com.ludot.config.enums.Teleportation.ALPHA), new StandardPath((byte) 37),
            Optional.of(new com.ludot.model.effect.Energized()), false, false, Optional.empty()));

        assertEquals("red player lands on a mystery cell and is teleported to 37.\n"
            + "red piece R1 teleported to Alpha.\n"
            + "red piece R1 feels energized, and movement speed doubles.\n", output());
    }

    @Test
    public void pieceTeleportedToBasePrintsBaseForTheTriggeredReset()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 2);
        view.onEvent(new com.ludot.view.observer.PieceTeleportedEvent(Colour.BLUE, piece,
            List.of(com.ludot.config.enums.Teleportation.BASE), null,
            Optional.empty(), false, true, Optional.empty()));

        assertEquals("blue player lands on a mystery cell and is teleported to Base.\n"
            + "blue piece B2 teleported to Base.\n", output());
    }

    @Test
    public void pieceTeleportedToBetaPrintsTheBriefingLine()
    {
        Piece piece = new Piece(Colour.GREEN, (byte) 3);
        view.onEvent(new com.ludot.view.observer.PieceTeleportedEvent(Colour.GREEN, piece,
            List.of(com.ludot.config.enums.Teleportation.BETA), new StandardPath((byte) 19),
            Optional.of(new com.ludot.model.effect.Briefing()), false, false, Optional.empty()));

        assertEquals("green player lands on a mystery cell and is teleported to 19.\n"
            + "green piece G3 teleported to Beta.\n"
            + "green piece G3 attends briefing and cannot move for four rounds.\n", output());
    }

    @Test
    public void pieceTeleportedToGammaClockwisePrintsTheDirectionFlip()
    {
        Piece piece = new Piece(Colour.YELLOW, (byte) 1);
        view.onEvent(new com.ludot.view.observer.PieceTeleportedEvent(Colour.YELLOW, piece,
            List.of(com.ludot.config.enums.Teleportation.GAMMA), new StandardPath((byte) 0),
            Optional.empty(), true, false, Optional.empty()));

        assertEquals("yellow player lands on a mystery cell and is teleported to 0.\n"
            + "yellow piece Y1 teleported to Gamma.\n"
            + "The yellow piece Y1, which was moving clockwise, has changed to moving counterclockwise.\n",
            output());
    }

    @Test
    public void pieceTeleportedGammaThenBetaCounterclockwisePrintsTheSpecialBetaLine()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 4);
        view.onEvent(new com.ludot.view.observer.PieceTeleportedEvent(Colour.BLUE, piece,
            List.of(com.ludot.config.enums.Teleportation.GAMMA, com.ludot.config.enums.Teleportation.BETA),
            new StandardPath((byte) 19), Optional.of(new com.ludot.model.effect.Briefing()),
            false, false, Optional.empty()));

        assertEquals("blue player lands on a mystery cell and is teleported to 19.\n"
            + "blue piece B4 teleported to Gamma.\n"
            + "The blue piece B4 is moving in a counterclockwise direction. Teleporting to Beta from Gamma.\n"
            + "blue piece B4 attends briefing and cannot move for four rounds.\n", output());
    }

    @Test
    public void pieceTeleportedToApproachWithSickPrintsTheSickLine()
    {
        Piece piece = new Piece(Colour.RED, (byte) 2);
        view.onEvent(new com.ludot.view.observer.PieceTeleportedEvent(Colour.RED, piece,
            List.of(com.ludot.config.enums.Teleportation.APPROACH), new StandardPath((byte) 20),
            Optional.of(new com.ludot.model.effect.Sick()), false, false, Optional.empty()));

        assertEquals("red player lands on a mystery cell and is teleported to 20.\n"
            + "red piece R2 teleported to Approach.\n"
            + "red piece R2 feels sick, and movement speed halves.\n", output());
    }

    @Test
    public void briefingEarlyReleaseEventPrintsTheExactLine()
    {
        Piece piece = new Piece(Colour.BLUE, (byte) 1);
        view.onEvent(new com.ludot.view.observer.BriefingEarlyReleaseEvent(Colour.BLUE, piece));

        assertEquals("blue piece B1 is movement-restricted and has rolled three consecutively. "
            + "Teleporting piece B1 to base.\n", output());
    }
}
