package com.ludot.model.player.action;

import com.ludot.model.piece.Blockade;


/** Green's T-4 action: move a whole blockade by roll / size cells. */
public record MoveBlockade(Blockade blockade, byte roll) implements PlayerAction {}
