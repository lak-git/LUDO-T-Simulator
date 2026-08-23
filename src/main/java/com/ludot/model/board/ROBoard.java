package com.ludot.model.board;

import java.util.Optional;
import com.ludot.config.enums.Colour;
import com.ludot.config.enums.Direction;
import com.ludot.model.board.cell.MysteryCell;
import com.ludot.model.piece.Movable;
import com.ludot.model.piece.Piece;
import com.ludot.model.position.BoardPosition;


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
}
