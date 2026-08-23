package com.ludot.model.player.action;


public sealed interface PlayerAction permits MoveFrombase, AdvancePiece, MoveBlockade, NoLegalMove{}
