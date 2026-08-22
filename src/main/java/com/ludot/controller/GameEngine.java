package com.ludot.controller;

import com.ludot.model.board.Board;
import com.ludot.model.player.Player;
import com.ludot.service.TurnResolutionService;
import com.ludot.utils.random.Dice;
import com.ludot.utils.random.Coin;


public class GameEngine
{
    public static Board board;
    public static Player[] players;
    public static Dice dice;
    public static Coin coin;
    public static TurnResolutionService service;

    // TODO: Need to Implement
    public void run() {};
    
    private void playRound() {};
    
    private void playTurn(Player player) {};
}
