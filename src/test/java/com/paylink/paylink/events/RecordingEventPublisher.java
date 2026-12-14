package com.paylink.paylink.events;

import org.springframework.context.ApplicationEventPublisher;

import java.util.ArrayList;
import java.util.List;

/** Test double that records every published domain event. */
public class RecordingEventPublisher implements ApplicationEventPublisher {

    private final List<Object> events = new ArrayList<>();

    @Override
    public void publishEvent(Object event) {
        events.add(event);
    }

    /** All events published so far, in publication order. */
    public List<Object> events() {
        return List.copyOf(events);
    }

    /** The published events of one type, in publication order. */
    public <T> List<T> eventsOfType(Class<T> type) {
        return events.stream()
                .filter(type::isInstance)
                .map(type::cast)
                .toList();
    }
}
