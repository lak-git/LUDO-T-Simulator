package com.ludot.view.observer;


public sealed interface GameEvent permits
    PlayerAnnouncedEvent, RollOffRollEvent, RollOffResultEvent, DiceRolledEvent,
    PieceMovedToStartEvent, PieceAdvancedEvent, PieceBlockedEvent, PieceCapturedEvent,
    CoinTossedEvent, BlockadeFormedEvent, BlockadeMovedEvent, BlockadeCapturedEvent, BlockadeBrokenEvent,
    HomeGateOpenedEvent,
    MysteryCellSpawnedEvent, PieceTeleportedEvent, BriefingEarlyReleaseEvent,
    RoundStatusEvent, RoundCompletedEvent, PlayerWonEvent
{
}
