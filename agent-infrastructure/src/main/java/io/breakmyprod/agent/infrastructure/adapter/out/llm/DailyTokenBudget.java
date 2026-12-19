package io.breakmyprod.agent.infrastructure.adapter.out.llm;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Stops using the language model before the free daily quota ends. Resets at midnight UTC. */
public class DailyTokenBudget {

    private final long limit;
    private final Clock clock;
    private LocalDate day = LocalDate.EPOCH;
    private long spent;

    public DailyTokenBudget(long limit, Clock clock) {
        this.limit = limit;
        this.clock = clock;
    }

    public synchronized boolean available() {
        startNewDayIfNeeded();
        return spent < limit;
    }

    public synchronized void spend(long tokens) {
        startNewDayIfNeeded();
        spent += tokens;
    }

    private void startNewDayIfNeeded() {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        if (!today.equals(day)) {
            day = today;
            spent = 0;
        }
    }
}
