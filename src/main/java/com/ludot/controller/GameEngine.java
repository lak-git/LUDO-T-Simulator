package com.ludot.controller;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.Home;
import com.ludot.service.MysteryCellService;
import com.ludot.service.TurnResolutionService;
import com.ludot.service.result.TurnOutcome;
import com.ludot.utils.random.Dice;
import com.ludot.view.observer.DiceRolledEvent;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.MysteryCellSpawnedEvent;
import com.ludot.view.observer.PieceStatus;
import com.ludot.view.observer.PlayerAnnouncedEvent;
import com.ludot.view.observer.RollOffResultEvent;
import com.ludot.view.observer.RollOffRollEvent;
import com.ludot.view.observer.RoundCompletedEvent;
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
    private final TurnEventPublisher turnEvents;
    private final Map<Colour, Integer> consecutiveSixes;


    public GameEngine(
        Board board, Player[] players, Dice dice, TurnResolutionService turnService,
        MysteryCellService mysteryService, GameEventPublisher publisher,
        RoundTracker roundTracker
        )
    {
        this.board = board;
        this.players = players;
        this.dice = dice;
        this.turnService = turnService;
        this.mysteryService = mysteryService;
        this.publisher = publisher;
        this.roundTracker = roundTracker;
        this.turnEvents = new TurnEventPublisher(publisher, board, players);
        this.consecutiveSixes = new EnumMap<>(Colour.class);
    }

    public void run()
    {
        // a. Announce players in fixed order RED, GREEN, YELLOW, BLUE.
        publishPlayerAnnouncements();

        // b. Roll-off: highest roll starts; ties re-roll among the tied players only.
        List<Colour> rotationOrder = rollOff();

        // c. Rounds until all four players have finished.
        while (!allFinished())
        {
            for (Player player : playersInRotation(rotationOrder))
            {
                if (!hasAllPiecesHome(player))
                {
                    playTurn(player);
                }
            }

            roundTracker.incrementRound();

            // M4 (T-10): the mystery-cell clock ticks at the round boundary,
            // after the round counter moved and before the round status.
            mysteryService.advanceClock(board);
            Optional<MysteryCell> spawned = mysteryService.spawnedThisRound();
            spawned.ifPresent(cell -> publisher.publish(
                new MysteryCellSpawnedEvent(cell.position(), cell.roundsRemaining())));

            // f. End-of-round status for every non-finished player.
            publishRoundStatuses();
            publisher.publish(new RoundCompletedEvent(roundTracker.roundNumber()));
        }
    }

    private void publishPlayerAnnouncements()
    {
        for (Colour colour : Colour.values())
        {
            publisher.publish(new PlayerAnnouncedEvent(colour));
        }
    }

    private void publishRoundStatuses()
    {
        for (Player player : players)
        {
            if (!hasAllPiecesHome(player))
            {
                publisher.publish(new RoundStatusEvent(roundTracker.roundNumber(), pieceStatusesOf(player),
                    Optional.ofNullable(board.currentMysteryCell())));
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

        while (true)
        {
            byte roll = dice.roll();
            publisher.publish(new DiceRolledEvent(colour, roll));

            Optional<TurnOutcome> forcedBreak = updateSixStreak(colour, roll, player);
            if (forcedBreak.isPresent())
            {
                if (forcedBreak.get().forcedBreakApplied())
                {
                    turnEvents.publishForcedBreakEvents(colour, forcedBreak.get());
                }
                // No bonus roll after a forced break: the turn passes either way.
                return;
            }

            // Snapshot the pieces' directions BEFORE the turn resolves: a
            // teleport during the turn may flip or reset the mover's direction,
            // and the movement event must report the direction the move used.
            Map<Piece, Direction> directionsBeforeTurn = snapshotDirections(player);

            TurnOutcome outcome = turnService.resolveTurn(player, roll, board, players);
            turnEvents.publishOutcomeEvents(colour, outcome, directionsBeforeTurn);

            // Rule 4 sixes + T-2 capture bonuses keep the turn going.
            if (!outcome.bonusRoll())
            {
                return;
            }
        }
    }

    /**
     * Advances the consecutive-six streak for {@code colour}. Returns a forced
     * break outcome when a third consecutive six was rolled (the streak resets
     * to zero and the turn must end), otherwise empty after persisting the
     * updated streak.
     */
    private Optional<TurnOutcome> updateSixStreak(Colour colour, byte roll, Player player)
    {
        int sixes = consecutiveSixes.getOrDefault(colour, 0);
        if (roll == DiceConstants.VALUE_TO_LEAVE_BASE)
        {
            sixes++;
            if (sixes >= DiceConstants.MAX_CONSECUTIVE_SIXES)
            {
                // T-6: on a third consecutive six a blockade must break; without
                // one the roll is forfeited as in M2 (Rule 4).
                consecutiveSixes.put(colour, 0);
                return Optional.of(turnService.resolveForcedBreak(player, board));
            }
        }
        else
        {
            sixes = 0;
        }
        consecutiveSixes.put(colour, sixes);
        return Optional.empty();
    }

    private Map<Piece, Direction> snapshotDirections(Player player)
    {
        Map<Piece, Direction> directionsBeforeTurn = new HashMap<>();
        for (Piece piece : player.pieces())
        {
            directionsBeforeTurn.put(piece, piece.direction());
        }
        return directionsBeforeTurn;
    }

    private List<PieceStatus> pieceStatusesOf(Player player)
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

    private boolean hasAllPiecesHome(Player player)
    {
        return hasAllPiecesHome(player.colour());
    }

    private boolean hasAllPiecesHome(Colour colour)
    {
        return countAtHome(colour) == BoardConstants.PIECES_PER_PLAYER;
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

    private boolean allFinished()
    {
        for (Player player : players)
        {
            if (!hasAllPiecesHome(player))
            {
                return false;
            }
        }
        return true;
    }
}
