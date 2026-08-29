package com.ludot.service.result;

import java.util.List;
import java.util.Optional;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Direction;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;


/**
 * Everything the engine needs to publish events for one resolved turn. Action,
 * validation and move are null when the turn was a T-6 forced break; the break
 * is then described by brokenBlockade / breakUnitsEach / breakMoves (the
 * stayer is brokenBlockade.occupants().get(0) after the break; each outcome's
 * piece() identifies its leaver).
 */
public class TurnOutcome
{
    private final PlayerAction action;
    private final ValidationResult validation;
    private final MoveOutcome move;
    private final boolean bonusRoll;
    private final boolean rollIgnored;
    private final CoinSide coinSide;
    private final Optional<Blockade> blockadeFormed;
    private final Optional<Blockade> capturedBlockade;
    private final boolean forcedBreakApplied;
    private final Optional<Blockade> movedBlockade;
    private final BoardPosition blockadeFrom;
    private final BoardPosition blockadeTo;
    private final byte blockadeUnits;
    private final Direction blockadeDirection;
    private final List<MoveOutcome> breakMoves;
    private final Blockade brokenBlockade;
    private final byte breakUnitsEach;
    private final boolean homeGateOpened;
    private final Optional<TeleportOutcome> teleport;
    private final List<Piece> briefingReleased;


    public TurnOutcome(PlayerAction action, ValidationResult validation, MoveOutcome move,
                       boolean bonusRoll, boolean rollIgnored, CoinSide coinSide,
                       Optional<Blockade> blockadeFormed, Optional<Blockade> capturedBlockade,
                       boolean forcedBreakApplied, Optional<Blockade> movedBlockade,
                       BoardPosition blockadeFrom, BoardPosition blockadeTo, byte blockadeUnits,
                       Direction blockadeDirection, List<MoveOutcome> breakMoves,
                       Blockade brokenBlockade, byte breakUnitsEach, boolean homeGateOpened,
                       Optional<TeleportOutcome> teleport, List<Piece> briefingReleased)
    {
        this.action = action;
        this.validation = validation;
        this.move = move;
        this.bonusRoll = bonusRoll;
        this.rollIgnored = rollIgnored;
        this.coinSide = coinSide;
        this.blockadeFormed = blockadeFormed;
        this.capturedBlockade = capturedBlockade;
        this.forcedBreakApplied = forcedBreakApplied;
        this.movedBlockade = movedBlockade;
        this.blockadeFrom = blockadeFrom;
        this.blockadeTo = blockadeTo;
        this.blockadeUnits = blockadeUnits;
        this.blockadeDirection = blockadeDirection;
        this.breakMoves = breakMoves;
        this.brokenBlockade = brokenBlockade;
        this.breakUnitsEach = breakUnitsEach;
        this.homeGateOpened = homeGateOpened;
        this.teleport = teleport;
        this.briefingReleased = List.copyOf(briefingReleased);
    }

    /** Null when nothing was decided/executed (forced break, no legal move, ignored roll). */
    public PlayerAction action()
    {
        return action;
    }

    /** Null for forced-break outcomes. */
    public ValidationResult validation()
    {
        return validation;
    }

    /** Null when nothing was executed (no legal move, ignored roll, forced break). */
    public MoveOutcome move()
    {
        return move;
    }

    public boolean bonusRoll()
    {
        return bonusRoll;
    }

    public boolean rollIgnored()
    {
        return rollIgnored;
    }

    /** The T-1 toss result; null for non-exit actions. */
    public CoinSide coinSide()
    {
        return coinSide;
    }

    public Optional<Blockade> blockadeFormed()
    {
        return blockadeFormed;
    }

    /** An equal-size opponent blockade captured by a moving blockade (T-8). */
    public Optional<Blockade> capturedBlockade()
    {
        return capturedBlockade;
    }

    public boolean forcedBreakApplied()
    {
        return forcedBreakApplied;
    }

    /** Present when the strategy's action was a blockade move. */
    public Optional<Blockade> movedBlockade()
    {
        return movedBlockade;
    }

    public BoardPosition blockadeFrom()
    {
        return blockadeFrom;
    }

    public BoardPosition blockadeTo()
    {
        return blockadeTo;
    }

    public byte blockadeUnits()
    {
        return blockadeUnits;
    }

    public Direction blockadeDirection()
    {
        return blockadeDirection;
    }

    /** Per-leaver outcomes of a forced break (each outcome.piece() is its leaver). */
    public List<MoveOutcome> breakMoves()
    {
        return breakMoves;
    }

    public Blockade brokenBlockade()
    {
        return brokenBlockade;
    }

    public byte breakUnitsEach()
    {
        return breakUnitsEach;
    }

    /** True only on the turn the T-7 home-gate buffer crossed HOME_GATE_BUFFER. */
    public boolean homeGateOpened()
    {
        return homeGateOpened;
    }

    /** Present when the executed advance landed on the active mystery cell. */
    public Optional<TeleportOutcome> teleport()
    {
        return teleport;
    }

    /** Briefing pieces released to base by a third consecutive three THIS turn. */
    public List<Piece> briefingReleased()
    {
        return briefingReleased;
    }
}
