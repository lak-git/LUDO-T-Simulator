package com.ludot.view.observer;

import java.util.ArrayList;
import java.util.List;


public class SimpleGameEventPublisher implements GameEventPublisher
{
    private final List<GameEventListener> listeners = new ArrayList<>();

    @Override
    public void subscribe(GameEventListener eventListener)
    {
        listeners.add(eventListener);
    }

    @Override
    public void publish(GameEvent event)
    {
        for (GameEventListener listener : listeners)
        {
            listener.onEvent(event);
        }
    }
}
