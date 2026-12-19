package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.timeline.TimelineEvent;

public interface TimelineBroadcaster {

    void broadcast(TimelineEvent event);
}
