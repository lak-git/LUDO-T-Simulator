package com.ludot.model.player.action;

import com.ludot.model.piece.Piece;


public record MoveFromBase(Piece piece) implements PlayerAction {}
