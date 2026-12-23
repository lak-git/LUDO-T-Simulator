package com.ludot;

import java.util.List;
import com.ludot.config.constant.DiceConstants;
import com.ludot.config.enums.Colour;
import com.ludot.controller.GameEngine;
import com.ludot.controller.RoundTracker;
import com.ludot.model.board.FourPlayerBoard;
import com.ludot.model.piece.Piece;
import com.ludot.model.player.AIPlayer;
import com.ludot.model.player.Player;
import com.ludot.model.player.strategy.BlueStrategy;
import com.ludot.model.player.strategy.GreenStrategy;
import com.ludot.model.player.strategy.RedStrategy;
import com.ludot.model.player.strategy.YellowStrategy;
import com.ludot.service.LudoBlockadeService;
import com.ludot.service.LudoMoveExecutor;
import com.ludot.service.LudoMoveValidator;
import com.ludot.service.LudoMysteryCellService;
import com.ludot.service.LudoTurnResolutionService;
import com.ludot.service.MysteryCellService;
import com.ludot.utils.random.Coin;
import com.ludot.utils.random.DefaultRNG;
import com.ludot.utils.random.Dice;
import com.ludot.utils.random.RNG;
import com.ludot.view.ConsoleGameView;
import com.ludot.view.observer.GameEventPublisher;
import com.ludot.view.observer.SimpleGameEventPublisher;


public class App
{
    public static void main(String[] args)
    {
        long seed = getSeedFromArgs(args);
        RNG rng = new DefaultRNG(seed);
        Dice dice = new Dice(rng, DiceConstants.SIDES);
        Coin coin = new Coin(rng);

        FourPlayerBoard board = new FourPlayerBoard();

        Player[] players = new Player[] {
            new AIPlayer(Colour.RED, piecesOf(Colour.RED), new RedStrategy()),
            new AIPlayer(Colour.GREEN, piecesOf(Colour.GREEN), new GreenStrategy()),
            new AIPlayer(Colour.YELLOW, piecesOf(Colour.YELLOW), new YellowStrategy()),
            new AIPlayer(Colour.BLUE, piecesOf(Colour.BLUE), new BlueStrategy())
        };

        LudoMoveValidator validator = new LudoMoveValidator();
        LudoMoveExecutor executor = new LudoMoveExecutor();
        LudoBlockadeService blockadeService = new LudoBlockadeService(validator, executor);
        MysteryCellService mysteryService = new LudoMysteryCellService(rng);
        LudoTurnResolutionService turnService = new LudoTurnResolutionService(
            validator, executor, blockadeService, mysteryService, coin
        );

        GameEventPublisher publisher = new SimpleGameEventPublisher();
        publisher.subscribe(new ConsoleGameView(System.out));

        RoundTracker roundTracker = new RoundTracker();
        GameEngine engine = new GameEngine(
            board, players, dice, turnService, mysteryService, publisher, roundTracker
        );
        engine.run();
    }

    private static List<Piece> piecesOf(Colour colour)
    {
        return List.of(
            new Piece(colour, (byte) 1),
            new Piece(colour, (byte) 2),
            new Piece(colour, (byte) 3),
            new Piece(colour, (byte) 4));
    }

    private static long getSeedFromArgs(String[] args)
    {
        if (args.length > 0)
        {
            for (int i = 0; i < args.length; i++) {
            if ("--seed".equals(args[i]) && i + 1 < args.length) {
                try { return Long.parseLong(args[i + 1]); }
                catch (NumberFormatException e)
                {
                    System.err.println("Error: Seed must be a valid number.");
                    System.exit(1);
                }
            }
        }
        }
        return System.currentTimeMillis();
    }
}
