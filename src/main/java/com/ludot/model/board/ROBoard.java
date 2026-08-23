package com.ludot.model.board;

import java.util.Optional;
import com.ludot.config.enums.Colour;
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
     * Pure clockwise geometry: the cell a piece of {@code colour} would land on after
     * {@code steps} cells from {@code from}, ignoring board occupancy. Empty when the
     * move is impossible (leaving base/home, or overshooting past Home).
     * NOTE for M3: this method gains a Direction parameter in M3; keep it documented here.
     */
    Optional<BoardPosition> destinationAfter(BoardPosition from, int steps, Colour colour);
}
