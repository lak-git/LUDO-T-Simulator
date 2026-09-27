package com.ludot.model.player.action;

import com.ludot.model.piece.Blockade;


public record MoveBlockade(Blockade blockade, byte roll) implements PlayerAction {}
