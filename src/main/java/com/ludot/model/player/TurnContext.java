package com.ludot.model.player;

import com.ludot.model.board.ROBoard;
import com.ludot.model.player.Player;


public record TurnContext(byte roll, Player player, ROBoard board) {}
