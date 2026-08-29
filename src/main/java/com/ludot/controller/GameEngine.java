package com.ludot.controller;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.service.MysteryCellService;
import com.ludot.service.TurnResolutionService;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.BlockadeCapturedEvent;
import com.ludot.view.observer.BlockadeFormedEvent;
import com.ludot.view.observer.BlockadeMovedEvent;
import com.ludot.view.observer.BriefingEarlyReleaseEvent;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.HomeGateOpenedEvent;
import com.ludot.view.observer.MysteryCellSpawnedEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceBlockedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceStatus;
import com.ludot.view.observer.PieceTeleportedEvent;
import com.ludot.view.observer.PlayerAnnouncedEvent;
import com.ludot.view.observer.PlayerWonEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundStatusEvent;


public class GameEngine
{
    private final Board board;
    private final Player[] players;
    private final Dice dice;
    private final TurnResolutionService turnService;
    private final MysteryCellService mysteryService;
    private final GameEventPublisher publisher;
    private final RoundTracker roundTracker;
    private final Map<Colour, Integer> consecutiveSixes;


    public GameEngine(Board board, Player[] players, Dice dice, TurnResolutionService turnService,
                      MysteryCellService mysteryService, GameEventPublisher publisher,
                      RoundTracker roundTracker)
    {
        this.board = board;
        this.players = players;
        this.dice = dice;
        this.turnService = turnService;
        this.mysteryService = mysteryService;
        this.publisher = publisher;
        this.roundTracker = roundTracker;
        this.consecutiveSixes = new EnumMap<>(Colour.class);
    }

    public void run()
    {
        // a. Announce players in fixed order RED, GREEN, YELLOW, BLUE.
        for (Colour colour : Colour.values())
        {
            publisher.publish(new PlayerAnnouncedEvent(colour));
        }

        // b. Roll-off: highest roll starts; ties re-roll among the tied players only.
        List<Colour> rotationOrder = rollOff();

        // c. Rounds until all four players have finished.
        while (!allFinished())
        {
            for (Player player : playersInRotation(rotationOrder))
            {
                // Finished players are skipped: no roll, no message.
                if (!isFinished(player))
                {
                    playTurn(player);
                }
            }

            roundTracker.roundCompleted();

            // M4 (T-10): the mystery-cell clock ticks at the round boundary,
            // after the round counter moved and before the round status.
            Optional<MysteryCell> spawned = mysteryService.onRoundElapsed(board);
            spawned.ifPresent(cell -> publisher.publish(
                new MysteryCellSpawnedEvent(cell.position(), cell.roundsRemaining())));

            // f. End-of-round status for every non-finished player.
            for (Player player : players)
            {
                if (!isFinished(player))
                {
                    publisher.publish(new RoundStatusEvent(roundTracker.roundNumber(), statusesOf(player),
                        Optional.ofNullable(board.currentMysteryCell())));
                }
            }
        }
    }

    private List<Colour> rollOff()
    {
        List<Colour> contenders = List.of(Colour.RED, Colour.GREEN, Colour.YELLOW, Colour.BLUE);
        while (true)
        {
            List<Byte> values = new ArrayList<>();
            for (Colour colour : contenders)
            {
                values.add(dice.roll());
            }
            publisher.publish(new RollOffRollEvent(contenders, values));

            byte max = 0;
            for (byte value : values)
            {
                max = (byte) Math.max(max, value);
            }
            List<Colour> tied = new ArrayList<>();
            for (int i = 0; i < contenders.size(); i++)
            {
                if (values.get(i) == max)
                {
                    tied.add(contenders.get(i));
                }
            }

            if (tied.size() == 1)
            {
                Colour winner = tied.get(0);
                // Winner first, then the enum order continues cyclically (RED, GREEN, YELLOW, BLUE).
                List<Colour> rotation = rotationFrom(winner);
                roundTracker.setRotationOrder(rotation);
                publisher.publish(new RollOffResultEvent(winner, rotation));
                return rotation;
            }
            // FLAG: re-rolling only the tied players is our interpretation (assignment is silent).
            contenders = tied;
        }
    }

    private List<Colour> rotationFrom(Colour winner)
    {
        Colour[] all = Colour.values();
        List<Colour> order = new ArrayList<>();
        for (int i = 0; i < BoardConstants.PLAYER_COUNT; i++)
        {
            order.add(all[(winner.ordinal() + i) % BoardConstants.PLAYER_COUNT]);
        }
        return order;
    }

    private void playTurn(Player player)
    {
        Colour colour = player.colour();
        int sixes = consecutiveSixes.getOrDefault(colour, 0);

        while (true)
        {
            byte roll = dice.roll();
            publisher.publish(new DiceRolledEvent(colour, roll));

            if (roll == DiceConstants.VALUE_TO_LEAVE_BASE)
            {
                sixes++;
                if (sixes >= DiceConstants.MAX_CONSECUTIVE_SIXES)
                {
                    // T-6: on a third consecutive six a blockade must break; without
                    // one the roll is forfeited as in M2 (Rule 4).
                    consecutiveSixes.put(colour, 0);
                    TurnOutcome breakOutcome = turnService.resolveForcedBreak(player, board);
                    if (breakOutcome.forcedBreakApplied())
                    {
                        publishForcedBreakEvents(colour, breakOutcome);
                    }
                    // No bonus roll after a forced break: the turn passes either way.
                    return;
                }
            }
            else
            {
                sixes = 0;
            }
            consecutiveSixes.put(colour, sixes);

            // Snapshot the pieces' directions BEFORE the turn resolves: a
            // teleport during the turn may flip or reset the mover's direction,
            // and the movement event must report the direction the move used.
            Map<Piece, Direction> directionsBeforeTurn = new java.util.HashMap<>();
            for (Piece piece : player.pieces())
            {
                directionsBeforeTurn.put(piece, piece.direction());
            }

            TurnOutcome outcome = turnService.resolveTurn(player, roll, board, players);
            publishOutcomeEvents(colour, outcome, directionsBeforeTurn);

            // Rule 4 sixes + T-2 capture bonuses keep the turn going.
            if (!outcome.bonusRoll())
            {
                return;
            }
        }
    }

    private void publishOutcomeEvents(Colour colour, TurnOutcome outcome,
                                      Map<Piece, Direction> directionsBeforeTurn)
    {
        PlayerAction action = outcome.action();

        // M4 (T-13): briefing releases happened at the START of the turn.
        for (Piece released : outcome.briefingReleased())
        {
            publisher.publish(new BriefingEarlyReleaseEvent(colour, released));
        }

        // T-7: the home gate opened on THIS turn (the buffer crossed the
        // threshold while validating): announce it before the move events.
        if (outcome.homeGateOpened())
        {
            publisher.publish(new HomeGateOpenedEvent(colour));
        }

        if (outcome.rollIgnored())
        {
            // NoLegalMove, or a rejected action (Rule 7 ignore-and-pass).
            Piece piece = null;
            BoardPosition from = null;
            BoardPosition to = null;
            Piece blockingPiece = outcome.validation().blockingPiece().orElse(null);
            if (action instanceof MoveFrombase exit)
            {
                piece = exit.piece();
                // A blocked base exit: the attempted move is Base -> X.
                from = new Base();
                to = board.xCellFor(piece.colour);
            }
            else if (action instanceof AdvancePiece advance)
            {
                piece = advance.piece();
                from = board.positionOf(piece).orElse(null);
                if (from != null && piece.direction() != null)
                {
                    to = board.destinationAfter(from, advance.cells(), piece.direction(), piece.colour).orElse(null);
                }
            }
            publisher.publish(new PieceBlockedEvent(colour, piece, from, to, blockingPiece, null));
            return;
        }

        if (action instanceof MoveFrombase exit)
        {
            Piece piece = exit.piece();
            int onBoard = countOnBoard(colour);
            int onBase = BoardConstants.PIECES_PER_PLAYER - onBoard - countAtHome(colour);
            publisher.publish(new PieceMovedToStartEvent(colour, piece, onBoard, onBase));
            // T-1: the toss follows the move to X.
            if (outcome.coinSide() != null)
            {
                publisher.publish(new CoinTossedEvent(colour, outcome.coinSide()));
            }
            publishBlockadeFormed(colour, outcome, board.xCellFor(colour));
            publishSingleCapture(colour, outcome);
        }
        else if (action instanceof AdvancePiece advance)
        {
            Piece piece = advance.piece();
            MoveOutcome move = outcome.move();
            // The direction the move actually used (a teleport may have flipped
            // or reset the piece's stored direction during the turn).
            Direction moveDirection = directionsBeforeTurn.getOrDefault(piece, piece.direction());
            if (outcome.validation().partialMoveAllowed().isPresent())
            {
                // T-3 partial: the blocked event replaces the movement event
                // (a capture at the partial target still publishes its own event).
                BoardPosition attemptedTo = moveDirection == null ? move.to()
                    : board.destinationAfter(move.from(), advance.cells(), moveDirection, piece.colour)
                        .orElse(move.to());
                publisher.publish(new PieceBlockedEvent(colour, piece, move.from(), attemptedTo,
                    outcome.validation().blockingPiece().orElse(null),
                    outcome.validation().partialMoveAllowed().orElse(null)));
                publishSingleCapture(colour, outcome);
            }
            else
            {
                publisher.publish(new PieceAdvancedEvent(colour, piece, move.from(), move.to(),
                    advance.cells(), moveDirection));
                publishSingleCapture(colour, outcome);
            }
            publishBlockadeFormed(colour, outcome, move.to());
        }
        else if (action instanceof MoveBlockade moveBlockade)
        {
            MoveOutcome move = outcome.move();
            if (move != null && move.to() != null)
            {
                publisher.publish(new BlockadeMovedEvent(colour, moveBlockade.blockade(), move.from(), move.to(),
                    outcome.blockadeUnits(), outcome.blockadeDirection()));
                publishSingleCapture(colour, outcome);
                if (outcome.capturedBlockade().isPresent())
                {
                    Blockade captured = outcome.capturedBlockade().get();
                    int capturedOnBoard = countOnBoard(captured.occupants().get(0).colour);
                    int capturedOnBase = BoardConstants.PIECES_PER_PLAYER - capturedOnBoard
                        - countAtHome(captured.occupants().get(0).colour);
                    publisher.publish(new BlockadeCapturedEvent(colour, moveBlockade.blockade(),
                        captured.occupants().get(0).colour, captured, move.to(), capturedOnBoard, capturedOnBase));
                }
            }
        }

        // M4: mystery-cell teleports follow the movement events; a cancelled
        // teleport (empty targets) prints nothing.
        if (outcome.teleport().isPresent() && !outcome.teleport().get().targets().isEmpty())
        {
            TeleportOutcome teleport = outcome.teleport().get();
            Piece piece = action instanceof AdvancePiece advance ? advance.piece() : null;
            publisher.publish(new PieceTeleportedEvent(colour, piece,
                teleport.targets(), teleport.finalPosition().orElse(null),
                teleport.statusApplied(), teleport.directionFlipped(), teleport.triggeredReset(),
                teleport.capturedVictim()));
            if (piece != null && teleport.capturedVictim().isPresent())
            {
                Piece victim = teleport.capturedVictim().get();
                BoardPosition at = teleport.finalPosition().orElseGet(
                    () -> board.currentMysteryCell() != null ? board.currentMysteryCell().position() : null);
                int capturedOnBoard = countOnBoard(victim.colour);
                int capturedOnBase = BoardConstants.PIECES_PER_PLAYER - capturedOnBoard
                    - countAtHome(victim.colour);
                publisher.publish(new PieceCapturedEvent(colour, piece, victim.colour, victim, at,
                    capturedOnBoard, capturedOnBase));
            }
        }

        // e. Win check after each executed move.
        if (isFinished(colour))
        {
            publisher.publish(new PlayerWonEvent(colour));
        }
    }

    private void publishSingleCapture(Colour colour, TurnOutcome outcome)
    {
        MoveOutcome move = outcome.move();
        if (move == null || move.captured().isEmpty())
        {
            return;
        }
        Piece victim = move.captured().get();
        // A blockade capturing a single piece speaks with its first occupant's name.
        Piece capturer = null;
        if (outcome.action() instanceof AdvancePiece advance)
        {
            capturer = advance.piece();
        }
        else if (outcome.action() instanceof MoveFrombase exit)
        {
            capturer = exit.piece();
        }
        else if (outcome.movedBlockade().isPresent())
        {
            capturer = outcome.movedBlockade().get().occupants().get(0);
        }
        if (capturer == null)
        {
            return;
        }
        int capturedOnBoard = countOnBoard(victim.colour);
        int capturedOnBase = BoardConstants.PIECES_PER_PLAYER - capturedOnBoard - countAtHome(victim.colour);
        publisher.publish(new PieceCapturedEvent(colour, capturer, victim.colour, victim, move.to(),
            capturedOnBoard, capturedOnBase));
    }

    private void publishBlockadeFormed(Colour colour, TurnOutcome outcome, BoardPosition at)
    {
        if (outcome.blockadeFormed().isPresent())
        {
            publisher.publish(new BlockadeFormedEvent(colour, outcome.blockadeFormed().get(), at));
        }
    }

    private void publishForcedBreakEvents(Colour colour, TurnOutcome outcome)
    {
        Blockade blockade = outcome.brokenBlockade();
        Piece stayer = blockade.occupants().get(0);
        BoardPosition at = board.positionOf(stayer).orElse(null);

        List<Piece> leavers = new ArrayList<>();
        for (MoveOutcome move : outcome.breakMoves())
        {
            if (move.piece() != null)
            {
                leavers.add(move.piece());
            }
        }
        publisher.publish(new BlockadeBrokenEvent(colour, at, leavers, outcome.breakUnitsEach(), true, stayer));

        for (MoveOutcome move : outcome.breakMoves())
        {
            Piece leaver = move.piece();
            publisher.publish(new PieceAdvancedEvent(colour, leaver, move.from(), move.to(),
                outcome.breakUnitsEach(), leaver.direction()));
            if (move.captured().isPresent())
            {
                Piece victim = move.captured().get();
                int capturedOnBoard = countOnBoard(victim.colour);
                int capturedOnBase = BoardConstants.PIECES_PER_PLAYER - capturedOnBoard - countAtHome(victim.colour);
                publisher.publish(new PieceCapturedEvent(colour, leaver, victim.colour, victim, move.to(),
                    capturedOnBoard, capturedOnBase));
            }
        }

        if (isFinished(colour))
        {
            publisher.publish(new PlayerWonEvent(colour));
        }
    }

    private List<PieceStatus> statusesOf(Player player)
    {
        List<PieceStatus> statuses = new ArrayList<>();
        for (Piece piece : player.pieces())
        {
            BoardPosition location = board.positionOf(piece)
                .orElse(board.isAtHome(piece) ? new Home() : new Base());
            statuses.add(new PieceStatus(player.colour(), piece, location));
        }
        return statuses;
    }

    private List<Player> playersInRotation(List<Colour> rotationOrder)
    {
        List<Player> ordered = new ArrayList<>();
        for (Colour colour : rotationOrder)
        {
            for (Player player : players)
            {
                if (player.colour() == colour)
                {
                    ordered.add(player);
                }
            }
        }
        return ordered;
    }

    private int countOnBoard(Colour colour)
    {
        int count = 0;
        for (Piece piece : piecesOf(colour))
        {
            if (board.positionOf(piece).isPresent())
            {
                count++;
            }
        }
        return count;
    }

    private int countAtHome(Colour colour)
    {
        int count = 0;
        for (Piece piece : piecesOf(colour))
        {
            if (board.isAtHome(piece))
            {
                count++;
            }
        }
        return count;
    }

    private List<Piece> piecesOf(Colour colour)
    {
        for (Player player : players)
        {
            if (player.colour() == colour)
            {
                return player.pieces();
            }
        }
        return List.of();
    }

    private boolean isFinished(Player player)
    {
        return isFinished(player.colour());
    }

    private boolean isFinished(Colour colour)
    {
        return countAtHome(colour) == BoardConstants.PIECES_PER_PLAYER;
    }

    private boolean allFinished()
    {
        for (Player player : players)
        {
            if (!isFinished(player))
            {
                return false;
            }
        }
        return true;
    }
}
