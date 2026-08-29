package com.ludot.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.ludot.config.constant.BlockadeConstants;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.CoinSide;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.Board;
import com.ludot.model.effect.Briefing;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.Player;
import com.ludot.model.player.TurnContext;
import com.ludot.model.player.action.AdvancePiece;
import com.ludot.model.player.action.MoveBlockade;
import com.ludot.model.player.action.MoveFrombase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.MoveOutcome;
import com.ludot.service.result.TeleportOutcome;
import com.ludot.service.result.TurnOutcome;
import com.ludot.service.result.ValidationResult;
import com.ludot.utils.random.Coin;


/**
 * Facade: validates, tosses the coin for base exits (T-1), executes, and
 * aggregates everything the engine needs into a TurnOutcome. Blockade moves are
 * executed by the blockade service; forced breaks are delegated wholesale.
 * M4: observes every owner roll per piece (Briefing triple-3 release), resolves
 * mystery-cell landings after a successful advance, and ticks effect countdowns
 * at the end of the turn.
 */
public class LudoTurnResolutionService implements TurnResolutionService
{
    /**
     * T-7 home-gate buffer: consecutive turns of a player where all pieces of
     * all OTHER players are Home. Only after this many consecutive turns does
     * the capture gate open for the player. Easy to re-tune.
     */
    static final byte HOME_GATE_BUFFER = 3;

    private final MoveValidator validator;
    private final MoveExecutor executor;
    private final BlockadeService blockadeService;
    private final MysteryCellService mysteryService;
    private final Coin coin;
    private final byte[] homeGateBuffer = new byte[Colour.values().length];


    public LudoTurnResolutionService(MoveValidator validator, MoveExecutor executor,
                                     BlockadeService blockadeService, MysteryCellService mysteryService,
                                     Coin coin)
    {
        this.validator = validator;
        this.executor = executor;
        this.blockadeService = blockadeService;
        this.mysteryService = mysteryService;
        this.coin = coin;
    }

    @Override
    public TurnOutcome resolveTurn(Player player, byte roll, Board board, Player[] players)
    {
        TurnContext context = new TurnContext(roll, player, board);

        // M4 (T-13): every piece of the player observes the roll BEFORE the
        // strategy decides; a briefing piece released by its third consecutive
        // three is reset to base and reported to the engine.
        List<Piece> briefingReleased = new ArrayList<>();
        for (Piece piece : player.pieces())
        {
            piece.state().observeRoll(roll);
            if (piece.state() instanceof Briefing briefing && briefing.isReleasedEarly())
            {
                // Only pieces on the board can be briefing (defensive).
                Optional<BoardPosition> position = board.positionOf(piece);
                if (position.isPresent())
                {
                    board.clear(position.get());
                    piece.resetToBase();
                    briefingReleased.add(piece);
                }
            }
        }

        PlayerAction action = player.decide(context);

        // T-7 home gate: BEFORE validation, count the consecutive turns in which
        // all 12 pieces of the other players are Home. Opponents sitting in base
        // do NOT open the gate; only after HOME_GATE_BUFFER consecutive turns.
        int bufferIndex = player.colour().ordinal();
        boolean allOthersHome = allOtherPlayersHome(player, players, board);
        if (allOthersHome)
        {
            homeGateBuffer[bufferIndex]++;
        }
        else
        {
            homeGateBuffer[bufferIndex] = 0;
        }
        boolean gateOpen = homeGateBuffer[bufferIndex] >= HOME_GATE_BUFFER;
        // True ONLY on the turn the buffer crosses the threshold (e.g. 2 -> 3).
        boolean homeGateOpened = allOthersHome && homeGateBuffer[bufferIndex] == HOME_GATE_BUFFER;

        boolean bonusRoll = roll == DiceConstants.VALUE_TO_LEAVE_BASE;
        CoinSide coinSide = null;
        boolean rollIgnored = false;
        MoveOutcome move = null;
        ValidationResult validation;

        if (action instanceof NoLegalMove)
        {
            // Rule 7: no legal move — the roll is ignored and the turn passes.
            validation = new ValidationResult(true, Optional.empty(), Optional.empty());
            rollIgnored = true;
        }
        else
        {
            validation = validator.validateMove(action, board, roll, gateOpen);
            if (!validation.isLegal())
            {
                rollIgnored = true;
            }
            else if (action instanceof MoveBlockade moveBlockade)
            {
                move = blockadeService.moveBlockade(moveBlockade.blockade(), roll, board, player.colour(),
                    gateOpen);
            }
            else
            {
                if (action instanceof MoveFrombase exit)
                {
                    // T-1: the toss happens after validating the exit and before
                    // executing it (deliberate deviation from the class reference,
                    // which placed Coin in the engine — flagged in the report).
                    coinSide = coin.toss();
                    exit.piece().changeDirection(
                        coinSide == CoinSide.HEADS ? Direction.CLOCKWISE : Direction.COUNTERCLOCKWISE);
                }
                move = executor.execute(action, validation, board);
            }
        }

        // T-2: a capture (single piece or blockade) grants a bonus roll.
        if (move != null && (move.captured().isPresent() || move.capturedBlockade().isPresent()))
        {
            bonusRoll = true;
        }

        // M4 (T-11): a successful single-piece advance landing on the active
        // mystery cell teleports. The piece must still sit there as a SINGLE
        // piece (it may have merged into an own blockade on the way — then the
        // "landing" was a join, not a mystery landing). A teleport capture
        // grants the T-2 bonus roll.
        Optional<TeleportOutcome> teleport = Optional.empty();
        if (action instanceof AdvancePiece advance && move != null && move.to() != null
            && board.currentMysteryCell() != null
            && move.to().equals(board.currentMysteryCell().position())
            && board.occupantAt(move.to()).orElse(null) == advance.piece())
        {
            teleport = Optional.of(mysteryService.resolveLanding(advance.piece(), board));
            if (teleport.get().capturedVictim().isPresent())
            {
                bonusRoll = true;
            }
        }

        // M4: effect countdowns tick at the END of the owner's turn. The piece
        // that received an effect THIS turn (a teleport) keeps its full
        // duration; every other piece (including Normal) ticks harmlessly.
        Piece effectRecipient = teleport.isPresent() && teleport.get().statusApplied().isPresent()
            && action instanceof AdvancePiece advance ? advance.piece() : null;
        for (Piece piece : player.pieces())
        {
            if (piece == effectRecipient)
            {
                continue;
            }
            piece.applyEffect(piece.state().afterTurnsElapsed());
        }

        Optional<Blockade> formed = move != null ? move.blockadeFormed() : Optional.empty();
        Optional<Blockade> capturedBlockade = move != null ? move.capturedBlockade() : Optional.empty();
        Optional<Blockade> movedBlockade = action instanceof MoveBlockade moveBlockade && move != null
            ? Optional.of(moveBlockade.blockade()) : Optional.empty();
        BoardPosition blockadeFrom = action instanceof MoveBlockade && move != null ? move.from() : null;
        BoardPosition blockadeTo = action instanceof MoveBlockade && move != null ? move.to() : null;
        byte blockadeUnits = action instanceof MoveBlockade moveBlockade
            ? (byte) (roll / moveBlockade.blockade().size()) : 0;
        Direction blockadeDirection = action instanceof MoveBlockade moveBlockade
            ? moveBlockade.blockade().direction() : null;

        return new TurnOutcome(action, validation, move, bonusRoll, rollIgnored, coinSide,
            formed, capturedBlockade, false, movedBlockade, blockadeFrom, blockadeTo,
            blockadeUnits, blockadeDirection, List.of(), null, (byte) 0, homeGateOpened,
            teleport, briefingReleased);
    }

    /** True when every piece of every OTHER player is Home (base-sitters do not count). */
    private static boolean allOtherPlayersHome(Player player, Player[] players, Board board)
    {
        for (Player other : players)
        {
            if (other.colour() == player.colour())
            {
                continue;
            }
            for (Piece piece : other.pieces())
            {
                if (!board.isAtHome(piece))
                {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public TurnOutcome resolveForcedBreak(Player player, Board board)
    {
        // The event needs the broken blockade and the units per leaver: find the
        // player's oldest blockade first (the service breaks exactly this one).
        Blockade oldest = null;
        for (Piece piece : player.pieces())
        {
            Optional<BoardPosition> position = board.positionOf(piece);
            if (position.isEmpty())
            {
                continue;
            }
            Optional<Blockade> blockade = blockadeService.blockadeAt(position.get(), board);
            if (blockade.isPresent() && blockade.get().occupants().get(0).colour == player.colour()
                && (oldest == null || blockade.get().formationSequence() < oldest.formationSequence()))
            {
                oldest = blockade.get();
            }
        }

        if (oldest == null)
        {
            // No blockade of this player on the board: nothing to break (the engine forfeits).
            return new TurnOutcome(null, null, null, false, false, null,
                Optional.empty(), Optional.empty(), false, Optional.empty(),
                null, null, (byte) 0, null, List.of(), null, (byte) 0, false,
                Optional.empty(), List.of());
        }

        byte leaverCount = (byte) (oldest.size() - 1);
        byte unitsEach = (byte) (BlockadeConstants.FORCED_BREAK_TOTAL_CELLS / leaverCount);
        List<MoveOutcome> breakMoves = new ArrayList<>(blockadeService.forceBreak(player, board));

        return new TurnOutcome(null, null, null, false, false, null,
            Optional.empty(), Optional.empty(), !breakMoves.isEmpty(), Optional.empty(),
            null, null, (byte) 0, null, breakMoves, oldest, unitsEach, false,
            Optional.empty(), List.of());
    }
}
