# LUDO-T — Class & Interface Reference (CCCP-1)

This is a first-cut catalogue of every interface, abstract class, and concrete class the design so far implies, organized by architectural layer (Controller → Service → Model → View, plus cross-cutting infrastructure). Method signatures here are a reasonable starting point, not gospel — expect to refine parameter/return types as you flesh out the diagram. The **responsibility split** between classes matters more than the exact signature; that's the part worth keeping stable.

Legend: 🔷 interface · 🔶 abstract class · ⬛ concrete class · 🔸 enum · 📦 record/value type

---

## 0. Cross-cutting value types & enums

- 🔸 **Colour** — `RED, GREEN, YELLOW, BLUE`
- 🔸 **Direction** — `CLOCKWISE, COUNTERCLOCKWISE`
- 🔸 **CoinSide** — `HEADS, TAILS`
- 🔸 **Teleportation** — `ALPHA, BETA, GAMMA, BASE, X, APPROACH` (T-11)

---

## 1. Infrastructure (RNG) — injected everywhere, owned by no single layer

- 🔷 **RNG** — `int nextIntBounded(int bound)`
- ⬛ **DefaultRNG** implements RNG — wraps `java.util.Random`; ctor `(long seed)`
- ⬛ **Dice** — composes RNG; ctor `(RNG, byte sides)`; `byte roll()`
- ⬛ **Coin** — composes RNG; ctor `(RNG)`; `CoinSide toss()`

*Justification: interface exists purely as a test-substitution seam (one production implementation), same reasoning as everywhere else DI is used below.*

---

## 2. Model layer

### 2.1 Position (sealed hierarchy)

- 🔷 **BoardPosition** (sealed) — permits `Base`, `Path`, `HomeStretch`, `Home`
- 📦 **Base** implements BoardPosition — no fields
- 📦 **Path** implements BoardPosition — `byte cellIndex` (0–51)
- 📦 **HomeStretch** implements BoardPosition — `Colour colour; byte offset` (0–4)
- 📦 **Home** implements BoardPosition — terminal, piece removed from board

*Justification: eliminates invalid states — a HomeStretch position can never accidentally hold a standard-path index. Avoids one "fat" value object with fields that are meaningless depending on type.*

### 2.2 Status effects (State pattern)

- 🔷 **EffectState** — `boolean canMove(); byte adjustRoll(byte roll); EffectState advanceTurn()`
- ⬛ **Normal** — no-op passthrough
- ⬛ **Energized** — holds `turnsRemaining`; doubles roll (T-12)
- ⬛ **Sick** — holds `turnsRemaining`; halves roll via integer division (T-12)
- ⬛ **Briefing** — holds `turnsRemaining` + `consecutiveRollCount`; `canMove()` false; tracks T-13's early-release-on-triple-3

*Justification: replaces scattered `if (piece.isEnergized())…` conditionals with polymorphism. Note: unlike a textbook State example, these are **not** stateless singletons — each carries a piece-specific countdown, so instantiate fresh per application rather than reusing shared instances.*

### 2.3 Movable (Composite pattern)

- 🔷 **Movable** — `Relocation moveBy(byte cells)`
- ⬛ **Piece** implements Movable — single-occupant case
- ⬛ **Blockade** implements Movable — 2–4 pieces sharing a cell; `moveBy()` splits cells via integer division among participants per T-4/T-6; direction resolved internally from whichever member piece has the longest remaining distance from home

- 📦 **Relocation** — `List<PieceMovement> movements`
- 📦 **PieceMovement** — `Piece piece; BoardPosition from; BoardPosition to`

*Justification: lets the Service layer call `movable.moveBy(roll)` uniformly whether it's one piece or a blockade, instead of branching on "is this a block?" everywhere.*

### 2.4 Piece

- ⬛ **Piece** implements Movable
  - Fields: `Colour colour; byte index (1–4); BoardPosition position; Direction direction; byte captureCount; EffectState state`
  - Methods: `relocateTo(BoardPosition); resetToBase()` (T-9 full reset); `recordCapture(); setDirection(Direction)` (T-1) + `flipDirection()` (T-14); `applyEffect(EffectState)`

### 2.5 Board

- 🔷 **ROBoard** — query-only surface: `Optional<Movable> occupantAt(BoardPosition); BoardPosition xCellFor(Colour); BoardPosition approachCellFor(Colour); MysteryCell currentMysteryCell(); boolean isEmpty(BoardPosition)`; plus default geometry queries `Direction blockadeDirection(Blockade)` (T-4, tie → CLOCKWISE) and `BoardPosition ringContinuation(BoardPosition, int, Direction)`
- 🔷 **Board** extends ROBoard (ReadOnly Board) — adds mutation surface: `place(Movable, BoardPosition); clear(BoardPosition); setMysteryCell(MysteryCell)`
- ⬛ **FourPlayerBoard** implements Board — the only implementation for CCCP-1; owns the 52-cell array + 4 home-stretch tracks

- 📦 **MysteryCell** — `BoardPosition location; byte roundsRemaining`

*Justification: narrow `Board` = DIP + testability (a fake 6-cell board is enough to unit test block/capture logic). `ROBoard` split = ISP — strategies get handed only the query half, so they physically cannot mutate state that isn't theirs to change.*

### 2.6 Player + Strategy (Strategy + Template Method + Chain of Responsibility)

- 🔷 **Player** — `Colour colour(); List<Piece> pieces(); PlayerAction decide(TurnContext context)`
- ⬛ **AIPlayer** implements Player — composes a `PlayerStrategy` via constructor, delegates `decide()` to it

- 📦 **TurnContext** — `byte roll; Player player; ROBoard board`

- 🔷 **PlayerStrategy** — `PlayerAction decide(TurnContext context)`
- 🔶 **AbstractPlayerStrategy** implements PlayerStrategy — Template Method: `final decide(context)` loops `priorityRules()` in order, returns the first applicable rule's action, else calls `fallbackMove(context)`.
  - `protected abstract List<PriorityRule> priorityRules();`
  - `protected PlayerAction fallbackMove(TurnContext context)` — shared default (Rule 7 ignore-and-pass / advance-only-active-piece)
- ⬛ **RedStrategy**, **GreenStrategy**, **YellowStrategy**, **BlueStrategy** extend AbstractPlayerStrategy — each supplies its own ordered `priorityRules()` list

- 🔷 **PriorityRule** — `boolean isApplicable(TurnContext context); PlayerAction apply(TurnContext context)`
- Representative concretes (one family per strategy — pattern repeats for each rule listed in the brief, not exhaustively enumerated here):
  - ⬛ `CaptureFirstRule` (Red — capture if possible, closest-to-home tiebreak)
  - ⬛ `SinglePieceOnBoardRule` (Red's one-active-piece constraint)
  - ⬛ `PreferBlockFormationRule`, `EmptyBaseOnSixRule` (Green)
  - ⬛ `MoveClosestToHomeRule` (Yellow)
  - ⬛ `CyclicPieceSelectionRule` (Blue; the mystery-cell preference is folded into this rule — `SeekOrAvoidMysteryCellRule` was deleted in M4)

- 🔷 **PlayerAction** (sealed) — permits:
  - 📦 `MoveFromBase(Piece piece)`
  - 📦 `AdvancePiece(Piece piece, byte cells)`
  - 📦 `NoLegalMove()` — triggers Rule 7

*Justification: Template Method fixes the shared "try priorities, else fallback" skeleton once, so it isn't reimplemented four times. Chain-of-Responsibility-style `PriorityRule` objects make each rule independently unit-testable and let you add/reorder a player's rules without touching the loop (OCP).*

---

## 3. Service layer

- 🔷 **MoveValidator** / ⬛ **LudoMoveValidator** — `ValidationResult validate(PlayerAction action, ROBoard board)`
- 🔷 **MoveExecutor** / ⬛ **LudoMoveExecutor** — `MoveOutcome execute(PlayerAction action, Board board)`
- 🔷 **BlockadeService** / ⬛ **LudoBlockadeService** — `Optional<Blockade> blockadeAt(BoardPosition, ROBoard); MoveOutcome moveBlockade(Blockade, byte roll, Board, boolean homeGateOpen)`; `List<MoveOutcome> forceBreak(Player, Board)` (T-6)
- 🔷 **MysteryCellService** / ⬛ **LudoMysteryCellService** — composes RNG; `void advanceClock(Board board)` + `Optional<MysteryCell> spawnedThisRound()` (T-10 spawn timing, command/query split); `TeleportOutcome resolveLanding(Piece piece, Board board)` (T-11–T-15)
- 🔷 **TurnResolutionService** / ⬛ **LudoTurnResolutionService** (facade) — composes the four services above; `TurnOutcome resolveTurn(Player player, byte roll, Board board)`

Result/value types (plain classes, not sealed — these are field bundles, not "kind of" hierarchies):

- ⬛ **ValidationResult** — `boolean legal; Optional<Piece> blockingPiece; Optional<BoardPosition> partialMoveAllowed` (Rule 7/T-3 partial move up to a block)
- ⬛ **MoveOutcome** — `BoardPosition from; BoardPosition to; Optional<Piece> captured; Optional<Blockade> blockadeFormed`
- ⬛ **TeleportOutcome** — `Teleportation destination; Optional<EffectState> statusApplied; boolean triggeredReset`
- ⬛ **TurnOutcome** — aggregates the above as applicable, plus `boolean bonusRoll` (Rule 4 six / T-2 capture bonus)

*Justification: interfaces at these boundaries exist so `TurnResolutionService` (and `GameEngine`, transitively) can be tested with stub collaborators — same rationale as `RNG`, applied consistently.*

---

## 4. Controller layer

- ⬛ **GameEngine** — composes `Board; List<Player>` (seated order); `Dice; Coin; TurnResolutionService; GameEventPublisher; RoundTracker`
  - `void run(); private void playRound(); private void playTurn(Player)`
- ⬛ **RoundTracker** — `int roundNumber; boolean mysteryCellClockStarted; List<Colour> rotationOrder` + increment/query methods

*Justification: `RoundTracker` split out from `GameEngine` keeps "decide sequencing" separate from "track counters" (SRP), and is independently testable.*

---

## 5. View layer (Observer)

- 🔷 **GameEvent** (sealed) — permits, among others:

| Event | Corresponds to |
|---|---|
| `DiceRolledEvent` | "[Colour] player rolled [value]." |
| `RollOffResultEvent` | roll-off + rotation-order messages |
| `PieceMovedToStartEvent` | Base → X message |
| `PieceAdvancedEvent` | standard-path movement message |
| `PieceBlockedEvent` | blocked / ignored / partial-move messages |
| `PieceCapturedEvent` | capture message |
| `BlockadeFormedEvent` / `BlockadeBrokenEvent` | block-related messages |
| `MysteryCellSpawnedEvent` / `MysteryCellTeleportEvent` | mystery cell messages |
| `StatusEffectAppliedEvent` | energized/sick/briefing messages |
| `RoundStatusEvent` | end-of-round piece-location block |
| `PlayerWonEvent` | win message |

- 🔷 **GameEventListener** — `void onEvent(GameEvent event)`
- 🔷 **GameEventPublisher** / ⬛ **SimpleGameEventPublisher** — `subscribe(GameEventListener); publish(GameEvent)`
- ⬛ **ConsoleGameView** implements GameEventListener — the *only* class producing the exact required message strings; dispatches via pattern-matching switch over the sealed `GameEvent`

*Note on Java version: exhaustive pattern-matching `switch` over a sealed interface is preview in Java 17, stable in Java 21 — worth locking in your target version now since it shapes how `ConsoleGameView` reads.*

---

## 6. Composition root

- ⬛ **App** (`main`) — builds the seeded `RNG`, `Dice`, `Coin`, `FourPlayerBoard`, four `AIPlayer`s with their strategies, the five services, `GameEngine`, registers `ConsoleGameView`, calls `engine.run()`. Contains **no** domain logic itself.

---

## 7. Design patterns — used vs. considered

| Pattern | Where | Why |
|---|---|---|
| Strategy | `PlayerStrategy` / `AIPlayer` | swap per-colour behaviour without touching `GameEngine` |
| State | `EffectState` | status effects change movement behaviour over time; replaces conditionals |
| Composite | `Movable` (`Piece`/`Blockade`) | uniform `moveBy()` call whether one piece or a blockade |
| Template Method | `AbstractPlayerStrategy.decide()` | shared "priorities, then fallback" skeleton across four strategies |
| Chain of Responsibility | `PriorityRule` list | each rule independently testable/orderable, OCP-friendly |
| Observer | `GameEvent` / `GameEventListener` | decouples domain logic from console formatting |

**Considered, not used** (worth a sentence each in your report):
- **Command** — considered for `PlayerAction`; rejected because there's no undo/redo/logging requirement, so a plain immutable value type is simpler and equally testable.
- **Adapter** — considered for board topology; rejected because there's no external/legacy interface to reconcile within CCCP-1's scope.
- **Visitor** — the SIGCSE paper uses it for board-state dispatch; rejected here because `EffectState` already dispatches cleanly via polymorphism without needing a separate double-dispatch mechanism.

---

## 8. SOLID at a glance

| Principle | Where it shows up |
|---|---|
| **S**RP | `MoveValidator` / `MoveExecutor` / `BlockadeService` / `MysteryCellService` each own exactly one rule concern instead of one "RuleEngine" god class |
| **O**CP | New `PriorityRule`s or `EffectState`s can be added without modifying `GameEngine` or `TurnResolutionService` |
| **L**SP | `AIPlayer` today, `HumanPlayer`/`MLPlayer` later — all substitutable wherever `Player` is expected |
| **I**SP | `ROBoard` vs `Board` — strategies only ever see query methods, never mutation methods |
| **D**IP | `GameEngine` and every Service depend on interfaces (`Board`, `MoveValidator`, `RNG`, …) injected via constructor, never concrete types |

---

*This is a first pass — as you draw relationships, you'll likely find a few signatures want adjusting (especially `Relocation`/`MoveOutcome`'s exact shape). That's expected; the layer boundaries and responsibility ownership are the part worth keeping fixed.*

---

## 9. Deviations from Reference (implementation decisions)

Verified against the M1 (implemented) code, which is authoritative where it disagrees with the sketches above:

- 🔷 **Movable** — M1 (implemented): a sealed **marker** interface (`permits Piece, Blockade`) with no methods; the reference's `moveBy(byte)` does not exist. *Movement math is a service-layer concern; Java 21 exhaustive `switch` replaces `instanceof` chains. Consequence: the `Relocation` and `PieceMovement` records were deleted.*
- ⬛ **Piece** — M1 (implemented): no `position` field and no `relocateTo()`/`moveBy()`; `direction` is `null` until first exit from base. *The board owns occupancy — single source of truth.*
- ⬛ **Blockade** — M1 (implemented): trimmed to `occupants` + `direction` only. *No `moveBy()`/`relocateTo()`/`state` — movement is service-layer, consistent with `Movable`.*
- 🔷 **Board.place** — M1 (implemented): implemented as `place(Movable, BoardPosition)`, not `place(Piece, BoardPosition)`, and it **replaces** the cell occupant. *Block merge/split logic is a service-layer concern.*
- ⬛ **Cell** — M1 (implemented): a real mutable class holding the `Movable` occupant, not a placeholder. *`FourPlayerBoard` needs a concrete occupancy slot per cell.*
- **Naming** — M1 (implemented): `Path`→`StandardPath`; `MysteryCell.location`→`position`; `MoveFromBase`→`MoveFrombase`; `afterTurnElapsed()`→`afterTurnsElapsed()`; `MoveValidator.validate`→`validateMove`; `ValidationResult.result`→`legal`. *Minor renames applied during implementation.*
- **Naming (M5)** — `changeDirection` split into `setDirection` (T-1 assignment) + `flipDirection()` (T-14); `MoveFrombase`→`MoveFromBase`; `afterTurnsElapsed()`→`advanceTurn()`; `updateMysteryCell`→`setMysteryCell`; `ValidationResult.isLegal()`→`legal()`; `AbstractPlayerStrategy.resolvedGeometry`→`predictedDestination`; `RoundTracker.roundCompleted`→`incrementRound`. *Clean Code refactor.*
- ⬛ **Piece / Blockade** — M1 (implemented): both are `final` classes. *Java requires sealed-interface permittees to be final, sealed, or non-sealed.*
- 🔷 **GameEvent** — M1 (implemented): currently an empty interface; the sealed event hierarchy lands in M2/M4. *`ConsoleGameView` is not implemented yet either (M2).*

## M4 deviations

Verified against the M4 (implemented) code:

- 🔷 **EffectState** — M4: gained `default void observeRoll(byte roll)` (a per-owner-roll observation hook called once per turn by the turn service); `adjustRoll(byte)` is documented and enforced as PURE (roll in, adjusted roll out) because both the validator (real movement) and the strategies (move prediction) call it. Briefing's triple-3 early-release logic moved from `adjustRoll` to `observeRoll`.
- ⬛ **SeekOrAvoidMysteryCellRule** — M4: DELETED; the blue mystery-cell preference folds into `CyclicPieceSelectionRule` (the preference ranks the cyclic candidate's move, and only the cyclic rule holds that state).
- ⬛ **TeleportOutcome** — M4: extended to `targets` (ordered `List<Teleportation>`, empty = cancelled teleport), `finalPosition` (`Optional`, empty for BASE/cancelled), `statusApplied`, `directionFlipped`, `triggeredReset`, `capturedVictim`. The old `destination`/`statusApplied`/`triggeredReset` triple was replaced wholesale (only the M2 stub referenced it).
- ⬛ **RoundTracker** — M4: `mysteryCellClockStarted` deleted; the mystery-cell spawn clock state (clockStarted, roundsSinceClockStart, lastSpawn) is owned entirely by `LudoMysteryCellService`.
- ⬛ **TurnOutcome** — M4: extended with `teleport` (`Optional<TeleportOutcome>`) and `briefingReleased` (`List<Piece>`); both construction sites in `LudoTurnResolutionService` pass them (empty for forced breaks).
- 📦 **MysteryCellConstants** — M4: javadoc corrected; offsets are COUNTERCLOCKWISE from the yellow approach cell (46) — Alpha = 37, Beta = 19, Gamma = 0. A static `destination(byte offset)` helper computes the cell. Raw offset values (9/27/46) unchanged.
- 🔷 **MysteryCellService** — M4: `onRoundElapsed(Board)` returns `Optional<MysteryCell>` (the newly spawned cell when a spawn happened that round, else empty) instead of `void`; M5: split into `void advanceClock(Board)` + `Optional<MysteryCell> spawnedThisRound()` (command/query separation).
- ⬛ **GameEngine** — M4: gained a `MysteryCellService` dependency (App wires it); the round boundary order is now incrementRound → advanceClock/spawnedThisRound (spawn event) → RoundStatusEvents, and the engine snapshots piece directions before each turn so movement events report the direction the move actually used (a teleport may flip or reset the mover's direction mid-turn). M5: the event-construction half moved to a new `TurnEventPublisher`.
- ⬛ **TurnOutcome** — M5: the 20-arg constructor was restructured into the remaining ~11 fields plus `Optional<BlockadeMoveReport>` and `Optional<ForcedBreakReport>`; the existing accessors delegate into the reports, so no caller changed.
- ⬛ **PieceTeleportedEvent** — M5: reduced to `(Colour, Piece, TeleportOutcome)` — the full teleport outcome is embedded and the view reads its targets/finalPosition/statusApplied/… directly.
- ⬛ **ValidationResult / MoveOutcome** — M5: telescoping constructors replaced with static factories (`rejected`/`resolved`/`resolvedPartial`/`noLegalMove`; `noMove`/`moved`/`captured`/`blockadeCaptured`).
