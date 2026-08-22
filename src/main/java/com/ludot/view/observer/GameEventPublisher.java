package com.ludot.view.observer;


public interface GameEventPublisher
{
    void subscribe(GameEventListener);
    void publish(GameEvent);
}
