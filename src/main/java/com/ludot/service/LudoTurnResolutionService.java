package com.ludot.service;

import java.util.ArrayList;
import java.util.EnumMap;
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
import com.ludot.model.player.action.MoveFromBase;
import com.ludot.model.player.action.NoLegalMove;
import com.ludot.model.player.action.PlayerAction;
import com.ludot.model.position.BoardPosition;
import com.ludot.service.result.BlockadeMoveReport;
import com.ludot.service.result.ForcedBreakReport;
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
    private final EnumMap<Colour, Byte> homeGateBuffer = new EnumMap<>(Colour.class);


    public LudoTurnResolutionService(
        MoveValidator validator, MoveExecutor executor,
        BlockadeService blockadeService,MysteryCellService mysteryService, Coin coin
)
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
        // Command/query exception: this mutates the board and returns the outcome
        // report the engine needs to publish events — the report is a log, not a query.
        TurnContext context = new TurnContext(roll, player, board);

        // M4 (T-13): a briefing piece released by its third consecutive three is
        // reset to base and reported to the engine.
        List<Piece> briefingReleased = releaseBriefingPieces(player, roll, board);

        PlayerAction action = player.decide(context);

        // T-7 home gate: BEFORE validation, count the consecutive turns in which
        // all 12 pieces of the other players are Home. Opponents sitting in base
        // do NOT open the gate; only after HOME_GATE_BUFFER consecutive turns.
        HomeGate gate = updateHomeGate(player, players, board);

        boolean bonusRoll = roll == DiceConstants.VALUE_TO_LEAVE_BASE;
        CoinSide coinSide = null;
        boolean rollIgnored = false;
        MoveOutcome move = null;
        ValidationResult validation;

        if (action instanceof NoLegalMove)
        {
            // Rule 7: no legal move — the roll is ignored and the turn passes.
            validation = ValidationResult.noLegalMove();
            rollIgnored = true;
        }
        else
        {
            validation = validator.validateMove(action, board, roll, gate.open());
            if (!validation.legal())
            {
                rollIgnored = true;
            }
            else if (action instanceof MoveBlockade moveBlockade)
            {
                move = blockadeService.moveBlockade(moveBlockade.blockade(), roll, board, gate.open());
            }
            else
            {
                if (action instanceof MoveFromBase exit)
                {
                    // T-1: the toss happens after validating the exit and before
                    // executing it (deliberate deviation from the class reference,
                    // which placed Coin in the engine — flagged in the report).
                    // Direction was ALREADY set by the turn service's coin toss — the executor must not re-toss.
                    coinSide = coin.toss();
                    exit.piece().setDirection(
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
        Optional<TeleportOutcome> teleport = resolveTeleport(action, move, board);
        if (teleport.isPresent() && teleport.get().capturedVictim().isPresent())
        {
            bonusRoll = true;
        }

        // M4: effect countdowns tick at the END of the owner's turn. The piece
        // that received an effect THIS turn (a teleport) keeps its full
        // duration; every other piece (including Normal) ticks harmlessly.
        tickEffects(player, teleport, action);

        Optional<Blockade> formed = move != null ? move.blockadeFormed() : Optional.empty();
        Optional<Blockade> capturedBlockade = move != null ? move.capturedBlockade() : Optional.empty();
        Optional<BlockadeMoveReport> blockadeMove = action instanceof MoveBlockade moveBlockade &&
        move != null ? Optional.of(new BlockadeMoveReport(
                Optional.of(moveBlockade.blockade()), move.from(), move.to(),
                (byte) (roll / moveBlockade.blockade().size()), moveBlockade.blockade().direction())
            ) : Optional.empty();

        return new TurnOutcome(
            action, validation, move, bonusRoll, rollIgnored, coinSide, formed,
            capturedBlockade, gate.opened(), teleport, briefingReleased, blockadeMove, Optional.empty()
        );
    }

    /**
     * M4 (T-13): every piece of the player observes the roll BEFORE the strategy
     * decides; a briefing piece released by its third consecutive three is reset
     * to base and returned to the caller for reporting.
     */
    private static List<Piece> releaseBriefingPieces(Player player, byte roll, Board board)
    {
        List<Piece> briefingReleased = new ArrayList<>();
        for (Piece piece : player.pieces())
        {
            // observeRoll is a hidden mutation: it advances the triple-3 counter
            // and flips releasedEarly, which the check below turns into a reset.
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
        return briefingReleased;
    }

    /** Advances the T-7 home-gate buffer and reports whether the gate is open / just opened. */
    private HomeGate updateHomeGate(Player player, Player[] players, Board board)
    {
        Colour colour = player.colour();
        boolean allOthersHome = allOtherPlayersHome(player, players, board);
        if (allOthersHome)
        {
            homeGateBuffer.merge(colour, (byte) 1, (current, increment) -> (byte) (current + increment));
        }
        else
        {
            homeGateBuffer.put(colour, (byte) 0);
        }
        boolean open = homeGateBuffer.getOrDefault(colour, (byte) 0) >= HOME_GATE_BUFFER;
        // True ONLY on the turn the buffer crosses the threshold (e.g. 2 -> 3).
        boolean opened = allOthersHome && homeGateBuffer.getOrDefault(colour, (byte) 0) == HOME_GATE_BUFFER;
        return new HomeGate(open, opened);
    }

    /** Resolves a mystery-cell landing after a successful single-piece advance; empty when none applies. */
    private Optional<TeleportOutcome> resolveTeleport(PlayerAction action, MoveOutcome move, Board board)
    {
        if (action instanceof AdvancePiece advance && move != null && move.to() != null
            && board.currentMysteryCell() != null
            && move.to().equals(board.currentMysteryCell().position())
            && board.occupantAt(move.to()).orElse(null) == advance.piece())
        {
            return Optional.of(mysteryService.resolveLanding(advance.piece(), board));
        }
        return Optional.empty();
    }

    /** Ticks every piece's effect countdown, skipping the piece that just received an effect this turn. */
    private static void tickEffects(Player player, Optional<TeleportOutcome> teleport, PlayerAction action)
    {
        Piece effectRecipient = teleport.isPresent() && teleport.get().statusApplied().isPresent()
            && action instanceof AdvancePiece advance ? advance.piece() : null;
        for (Piece piece : player.pieces())
        {
            if (piece == effectRecipient)
            {
                continue;
            }
            piece.applyEffect(piece.state().advanceTurn());
        }
    }

    private record HomeGate(boolean open, boolean opened) {}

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
        // Command/query exception: this mutates the board and returns the outcome
        // report the engine needs to publish events — the report is a log, not a query.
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
            return new TurnOutcome(
                null, null, null, false, false, null,
                Optional.empty(), Optional.empty(), false, Optional.empty(), List.of(),
                Optional.empty(), Optional.empty()
            );
        }

        byte leaverCount = (byte) (oldest.size() - 1);
        byte unitsEach = (byte) (BlockadeConstants.FORCED_BREAK_TOTAL_CELLS / leaverCount);
        List<MoveOutcome> breakMoves = new ArrayList<>(blockadeService.forceBreak(player, board));

        return new TurnOutcome(
            null, null, null, false, false, null,
            Optional.empty(), Optional.empty(), false, Optional.empty(), List.of(),
            Optional.empty(), Optional.of(new ForcedBreakReport(
                oldest, breakMoves, unitsEach, !breakMoves.isEmpty())
            )
        );
    }
}
