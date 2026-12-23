package com.ludot.model.player.action;


public sealed interface PlayerAction permits MoveFromBase, AdvancePiece, MoveBlockade, NoLegalMove{}
