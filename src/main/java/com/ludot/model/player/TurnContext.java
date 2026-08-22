package com.ludot.model.player;

import com.ludot.model.board.ROBoard;


public record TurnContext(byte roll, Player player, ROBoard board) {}
