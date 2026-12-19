package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.evidence.SystemHealth;
import io.breakmyprod.agent.domain.patch.SourceFile;

/** Read-only view of the shop. */
public interface Telemetry {

    SystemHealth health();

    String recentLogs();

    SourceFile source(String component);
}
