package com.ludot.model.board.cell;

import com.ludot.model.position.BoardPosition;


public record MysteryCell(BoardPosition position, byte roundsRemaining) {}
