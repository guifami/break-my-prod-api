package io.breakmyprod.lab.adapter.out.logs;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import io.breakmyprod.lab.application.port.out.LogReader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Keeps the last lines the shop logged, in memory. */
public class RecentLogs extends AppenderBase<ILoggingEvent> implements LogReader {

    private final int capacity;
    private final Deque<String> lines = new ArrayDeque<>();

    public RecentLogs(int capacity) {
        this.capacity = capacity;
    }

    @Override
    protected void append(ILoggingEvent event) {
        String logger = event.getLoggerName().substring(event.getLoggerName().lastIndexOf('.') + 1);
        String line = "%s [%s] %s - %s".formatted(event.getLevel(), event.getThreadName(), logger,
                event.getFormattedMessage());
        synchronized (lines) {
            lines.addLast(line);
            if (lines.size() > capacity) {
                lines.removeFirst();
            }
        }
    }

    @Override
    public List<String> recent() {
        synchronized (lines) {
            return List.copyOf(lines);
        }
    }

    @Override
    public void clear() {
        synchronized (lines) {
            lines.clear();
        }
    }
}
