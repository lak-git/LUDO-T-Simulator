package com.ludot.view.observer;


public sealed interface GameEvent permits
    PlayerAnnouncedEvent, RollOffRollEvent, RollOffResultEvent, DiceRolledEvent,
    PieceMovedToStartEvent, PieceAdvancedEvent, PieceBlockedEvent, PieceCapturedEvent,
    RoundStatusEvent, PlayerWonEvent
{
}
