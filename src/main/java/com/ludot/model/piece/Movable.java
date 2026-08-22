package com.ludot.model.piece;


/**
 * Anything that can occupy a board cell. Movement arithmetic is a
 * service-layer concern (M2/M3); this marker exists so the board can hold
 * either a single piece or a blockade in the same cell slot.
 */
public sealed interface Movable permits Piece, Blockade {}
