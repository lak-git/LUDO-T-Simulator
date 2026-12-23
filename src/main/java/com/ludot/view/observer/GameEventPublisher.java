package com.ludot.view.observer;


public interface GameEventPublisher
{
    void subscribe(GameEventListener eventListener);
    void publish(GameEvent event);
}
