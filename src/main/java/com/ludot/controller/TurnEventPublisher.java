package com.ludot.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.Base;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.view.observer.BlockadeBrokenEvent;
import com.ludot.view.observer.BlockadeCapturedEvent;
import com.ludot.view.observer.BlockadeFormedEvent;
import com.ludot.view.observer.BlockadeMovedEvent;
import com.ludot.view.observer.BriefingEarlyReleaseEvent;
import com.ludot.view.observer.CoinTossedEvent;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.HomeGateOpenedEvent;
import com.ludot.view.observer.PieceAdvancedEvent;
import com.ludot.view.observer.PieceBlockedEvent;
import com.ludot.view.observer.PieceCapturedEvent;
import com.ludot.view.observer.PieceMovedToStartEvent;
import com.ludot.view.observer.PieceTeleportedEvent;
import com.ludot.view.observer.PlayerWonEvent;


/**
 * Publishes the events for one resolved turn, exactly in the order the view
 * and tests pin. Split out of {@link GameEngine} so the engine keeps only the
 * turn-sequencing logic and this class owns all event construction.
 */
public class TurnEventPublisher
{
    private final GameEventPublisher publisher;
    private final Board board;
    private final Player[] players;


    public TurnEventPublisher(GameEventPublisher publisher, Board board, Player[] players)
    {
        this.publisher = publisher;
        this.board = board;
        this.players = players;
    }

    public void publishOutcomeEvents(
        Colour colour, TurnOutcome outcome, Map<Piece, Direction> directionsBeforeTurn
    )
    {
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
            publishIgnoredRoll(colour, outcome);
            return;
        }

        if (outcome.action() instanceof MoveFromBase exit)
        {
            publishExitOutcome(colour, outcome, exit);
        }
        else if (outcome.action() instanceof AdvancePiece advance)
        {
            publishAdvanceOutcome(colour, outcome, advance, directionsBeforeTurn);
        }
        else if (outcome.action() instanceof MoveBlockade moveBlockade)
        {
            publishBlockadeMoveOutcome(colour, outcome, moveBlockade);
        }

        // M4: mystery-cell teleports follow the movement events; a cancelled
        // teleport (empty targets) prints nothing.
        if (outcome.teleport().isPresent() && !outcome.teleport().get().targets().isEmpty())
        {
            publishTeleport(colour, outcome);
        }

        // e. Win check after each executed move.
        publishWinIfFinished(colour);
    }

    private void publishIgnoredRoll(Colour colour, TurnOutcome outcome)
    {
        // NoLegalMove, or a rejected action (Rule 7 ignore-and-pass).
        PlayerAction action = outcome.action();
        Piece piece = null;
        BoardPosition from = null;
        BoardPosition to = null;
        Piece blockingPiece = outcome.validation().blockingPiece().orElse(null);
        if (action instanceof MoveFromBase exit)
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
    }

    private void publishExitOutcome(Colour colour, TurnOutcome outcome, MoveFromBase exit)
    {
        Piece piece = exit.piece();
        int onBoardCount = countOnBoard(colour);
        int onBaseCount = BoardConstants.PIECES_PER_PLAYER - onBoardCount - countAtHome(colour);
        publisher.publish(new PieceMovedToStartEvent(colour, piece, onBoardCount, onBaseCount));
        // T-1: the toss follows the move to X.
        if (outcome.coinSide() != null)
        {
            publisher.publish(new CoinTossedEvent(colour, outcome.coinSide()));
        }
        publishBlockadeFormed(colour, outcome, board.xCellFor(colour));
        publishSingleCapture(colour, outcome);
    }

    private void publishAdvanceOutcome(
        Colour colour, TurnOutcome outcome,
        AdvancePiece advance, Map<Piece, Direction> directionsBeforeTurn
    )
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
            publisher.publish(
                new PieceBlockedEvent(
                    colour, piece, move.from(), attemptedTo,
                    outcome.validation().blockingPiece().orElse(null),
                    outcome.validation().partialMoveAllowed().orElse(null)
                )
            );
            publishSingleCapture(colour, outcome);
        }
        else
        {
            publisher.publish(
                new PieceAdvancedEvent(
                    colour, piece, move.from(), move.to(),
                    advance.cells(), moveDirection
                )
            );
            publishSingleCapture(colour, outcome);
        }
        publishBlockadeFormed(colour, outcome, move.to());
    }

    private void publishBlockadeMoveOutcome(Colour colour, TurnOutcome outcome, MoveBlockade moveBlockade)
    {
        MoveOutcome move = outcome.move();
        if (move != null && move.to() != null)
        {
            publisher.publish(
                new BlockadeMovedEvent(
                    colour, moveBlockade.blockade(), move.from(), move.to(),
                    outcome.blockadeUnits(), outcome.blockadeDirection()
                )
            );
            publishSingleCapture(colour, outcome);
            if (outcome.capturedBlockade().isPresent())
            {
                Blockade captured = outcome.capturedBlockade().get();
                int capturedOnBoardCount = countOnBoard(captured.occupants().get(0).colour);
                int capturedOnBaseCount = BoardConstants.PIECES_PER_PLAYER - capturedOnBoardCount
                    - countAtHome(captured.occupants().get(0).colour);
                publisher.publish(new BlockadeCapturedEvent(
                    colour, moveBlockade.blockade(), captured.occupants().get(0).colour,
                    captured, move.to(), capturedOnBoardCount, capturedOnBaseCount)
                );
            }
        }
    }

    private void publishTeleport(Colour colour, TurnOutcome outcome)
    {
        TeleportOutcome teleport = outcome.teleport().get();
        Piece piece = outcome.action() instanceof AdvancePiece advance ? advance.piece() : null;
        publisher.publish(new PieceTeleportedEvent(colour, piece, teleport));
        if (piece != null && teleport.capturedVictim().isPresent())
        {
            Piece victim = teleport.capturedVictim().get();
            BoardPosition at = teleport.finalPosition().orElseGet(
                () -> board.currentMysteryCell() != null ? board.currentMysteryCell().position() : null);
            int capturedOnBoardCount = countOnBoard(victim.colour);
            int capturedOnBaseCount = BoardConstants.PIECES_PER_PLAYER - capturedOnBoardCount
                - countAtHome(victim.colour);
            publisher.publish(new PieceCapturedEvent(colour, piece, victim.colour, victim, at,
                capturedOnBoardCount, capturedOnBaseCount));
        }
    }

    private void publishWinIfFinished(Colour colour)
    {
        if (hasAllPiecesHome(colour))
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
        else if (outcome.action() instanceof MoveFromBase exit)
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
        int capturedOnBoardCount = countOnBoard(victim.colour);
        int capturedOnBaseCount = BoardConstants.PIECES_PER_PLAYER - capturedOnBoardCount - countAtHome(victim.colour);
        publisher.publish(new PieceCapturedEvent(colour, capturer, victim.colour, victim, move.to(),
            capturedOnBoardCount, capturedOnBaseCount));
    }

    private void publishBlockadeFormed(Colour colour, TurnOutcome outcome, BoardPosition at)
    {
        if (outcome.blockadeFormed().isPresent())
        {
            publisher.publish(new BlockadeFormedEvent(colour, outcome.blockadeFormed().get(), at));
        }
    }

    public void publishForcedBreakEvents(Colour colour, TurnOutcome outcome)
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
        publisher.publish(new BlockadeBrokenEvent(
            colour, at, leavers, outcome.breakUnitsEach(), true, stayer)
        );

        for (MoveOutcome move : outcome.breakMoves())
        {
            Piece leaver = move.piece();
            publisher.publish(new PieceAdvancedEvent(colour, leaver, move.from(), move.to(),
                outcome.breakUnitsEach(), leaver.direction()));
            if (move.captured().isPresent())
            {
                Piece victim = move.captured().get();
                int capturedOnBoardCount = countOnBoard(victim.colour);
                int capturedOnBaseCount = BoardConstants.PIECES_PER_PLAYER - capturedOnBoardCount - countAtHome(victim.colour);
                publisher.publish(new PieceCapturedEvent(
                    colour, leaver, victim.colour, victim, move.to(),
                    capturedOnBoardCount, capturedOnBaseCount)
                );
            }
        }

        if (hasAllPiecesHome(colour))
        {
            publisher.publish(new PlayerWonEvent(colour));
        }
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

    private boolean hasAllPiecesHome(Colour colour)
    {
        return countAtHome(colour) == BoardConstants.PIECES_PER_PLAYER;
    }
}
