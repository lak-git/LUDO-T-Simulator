package com.ludot.controller;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.service.TurnResolutionService;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEventPublisher;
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


public class GameEngine
{
    private final Board board;
    private final List<Player> players;
    private final Dice dice;
    private final TurnResolutionService turnService;
    private final GameEventPublisher publisher;
    private final RoundTracker roundTracker;
    private final Map<Colour, Integer> consecutiveSixes;


    public GameEngine(Board board, List<Player> players, Dice dice, TurnResolutionService turnService,
                      GameEventPublisher publisher, RoundTracker roundTracker)
    {
        this.board = board;
        this.players = players;
        this.dice = dice;
        this.turnService = turnService;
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

            // f. End-of-round status for every non-finished player, then count the round.
            for (Player player : players)
            {
                if (!isFinished(player))
                {
                    publisher.publish(new RoundStatusEvent(roundTracker.roundNumber() + 1, statusesOf(player)));
                }
            }
            roundTracker.roundCompleted();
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
                    // Rule 4: a third consecutive six is ignored — forfeit the turn.
                    consecutiveSixes.put(colour, 0);
                    return;
                }
            }
            else
            {
                sixes = 0;
            }
            consecutiveSixes.put(colour, sixes);

            TurnOutcome outcome = turnService.resolveTurn(player, roll, board);
            publishOutcomeEvents(colour, outcome);

            if (roll != DiceConstants.VALUE_TO_LEAVE_BASE)
            {
                return;
            }
            // Rule 4 bonus roll: loop for the same player.
        }
    }

    private void publishOutcomeEvents(Colour colour, TurnOutcome outcome)
    {
        PlayerAction action = outcome.action();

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
                if (from != null)
                {
                    to = board.destinationAfter(from, advance.cells(), piece.colour).orElse(null);
                }
            }
            publisher.publish(new PieceBlockedEvent(colour, piece, from, to, blockingPiece));
            return;
        }

        if (action instanceof MoveFrombase exit)
        {
            Piece piece = exit.piece();
            int onBoard = countOnBoard(colour);
            int onBase = BoardConstants.PIECES_PER_PLAYER - onBoard - countAtHome(colour);
            publisher.publish(new PieceMovedToStartEvent(colour, piece, onBoard, onBase));
        }
        else if (action instanceof AdvancePiece advance)
        {
            Piece piece = advance.piece();
            MoveOutcome move = outcome.move();
            publisher.publish(new PieceAdvancedEvent(colour, piece, move.from(), move.to(),
                advance.cells(), Direction.CLOCKWISE));
            if (move.captured().isPresent())
            {
                Piece victim = move.captured().get();
                int capturedOnBoard = countOnBoard(victim.colour);
                int capturedOnBase = BoardConstants.PIECES_PER_PLAYER - capturedOnBoard - countAtHome(victim.colour);
                publisher.publish(new PieceCapturedEvent(colour, piece, victim.colour, victim, move.to(),
                    capturedOnBoard, capturedOnBase));
            }
        }

        // e. Win check after each executed move.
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
