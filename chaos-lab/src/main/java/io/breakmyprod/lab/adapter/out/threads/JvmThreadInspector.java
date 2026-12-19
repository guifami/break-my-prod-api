package io.breakmyprod.lab.adapter.out.threads;

import io.breakmyprod.lab.application.port.out.ThreadInspector;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Describes the threads that are running shop code. Everything else is noise for an investigation. */
public class JvmThreadInspector implements ThreadInspector {

    private static final String SHOP_PACKAGE = "io.breakmyprod.lab.shop.";

    @Override
    public String dump() {
        String shopThreads = Arrays.stream(ManagementFactory.getThreadMXBean().dumpAllThreads(true, true))
                .filter(thread -> shopFrames(thread).findAny().isPresent())
                .map(JvmThreadInspector::describe)
                .collect(Collectors.joining("\n\n"));
        return shopThreads.isEmpty() ? "No thread is running shop code." : shopThreads;
    }

    private static String describe(ThreadInfo thread) {
        String lock = Optional.ofNullable(thread.getLockName()).map(name -> "\n  waiting for " + name).orElse("");
        String owner = Optional.ofNullable(thread.getLockOwnerName()).map(name -> " held by " + name).orElse("");
        String frames = shopFrames(thread).map(frame -> "\n  at " + frame).collect(Collectors.joining());
        return "\"%s\" %s%s%s%s".formatted(thread.getThreadName(), thread.getThreadState(), lock, owner, frames);
    }

    private static Stream<StackTraceElement> shopFrames(ThreadInfo thread) {
        return Arrays.stream(thread.getStackTrace()).filter(frame -> frame.getClassName().startsWith(SHOP_PACKAGE));
    }
}
