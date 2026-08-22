package com.ludot.model.player.action;

import com.ludot.model.piece.Piece;


public record MoveFrombase(Piece piece) implements PlayerAction {}
