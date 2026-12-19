package io.breakmyprod.agent.domain.timeline;

/** A stored entry. The sequence orders events and lets a client resume from where it stopped. */
public record TimelineEvent(long sequence, TimelineEntry entry) {
}
