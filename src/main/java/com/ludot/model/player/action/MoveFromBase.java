package com.ludot.model.player.action;

import com.ludot.model.piece.Piece;


/**
 * Base-exit action (requires a six). The class reference names it
 * {@code MoveFromBase}; M1 briefly lowercased it to {@code MoveFrombase}
 * before M5 restored the reference's capitalisation — see the deviations in
 * docs/Class_Reference.md.
 */
public record MoveFromBase(Piece piece) implements PlayerAction {}
