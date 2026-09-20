package com.ludot.model.board;

import java.util.Optional;
import com.ludot.config.constant.BoardConstants;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Blockade;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;
import com.ludot.model.position.StandardPath;


public interface ROBoard
{
    Optional<Movable> occupantAt(BoardPosition position);

    BoardPosition xCellFor(Colour colour);

    BoardPosition approachCellFor(Colour colour);

    MysteryCell currentMysteryCell();

    boolean isEmpty(BoardPosition position);

    /** The cell currently holding the piece, or empty if it is in base or finished. */
    Optional<BoardPosition> positionOf(Piece piece);

    /** True once the piece has been placed into Home (it is then removed from the game). */
    boolean isAtHome(Piece piece);

    /**
     * Pure geometry: the cell a piece of {@code colour} would land on after
     * {@code steps} cells from {@code from} in {@code direction}, ignoring board
     * occupancy. Empty when the move is impossible (leaving base/home, or
     * overshooting past Home). The home stretch is one-way toward Home: the
     * direction only applies on the standard path.
     */
    Optional<BoardPosition> destinationAfter(BoardPosition from, int steps, Direction direction, Colour colour);

    /**
     * T-4 direction: the direction of the member with the longest remaining
     * geometric distance to home; tie -> CLOCKWISE. All members share one cell,
     * so the first member decides.
     * CW member at i -> (approach - i) mod 52 + 6; CCW member at i -> (i - approach) mod 52 + 6.
     */
    default Direction blockadeDirection(Blockade blockade)
    {
        Colour colour = blockade.occupants().get(0).colour;
        Optional<BoardPosition> position = positionOf(blockade.occupants().get(0));
        if (position.isEmpty() || !(position.get() instanceof StandardPath path))
        {
            // In the stretch (one-way) or absent: default clockwise.
            return Direction.CLOCKWISE;
        }
        int i = path.cellIndex();
        int approach = ((StandardPath) approachCellFor(colour)).cellIndex();
        int clockwiseDistance = safeMod(approach - i) + BoardConstants.HOME_STRETCH_LENGTH + 1;
        int counterDistance = safeMod(i - approach) + BoardConstants.HOME_STRETCH_LENGTH + 1;
        return clockwiseDistance >= counterDistance ? Direction.CLOCKWISE : Direction.COUNTERCLOCKWISE;
    }

    /** The ring cell reached by {@code steps} cells if the home stretch did not exist. */
    default BoardPosition ringContinuation(BoardPosition from, int steps, Direction direction)
    {
        int i = ((StandardPath) from).cellIndex();
        int target = direction == Direction.CLOCKWISE ? i + steps : i - steps;
        return new StandardPath((byte) safeMod(target));
    }

    private static int safeMod(int x)
    {
        return ((x % BoardConstants.STANDARD_PATH_LENGTH) + BoardConstants.STANDARD_PATH_LENGTH)
            % BoardConstants.STANDARD_PATH_LENGTH;
    }
}
