package com.ludot.model.player.action;

import com.ludot.model.piece.Piece;


public record AdvancePiece(Piece piece, byte cells) implements PlayerAction {}
