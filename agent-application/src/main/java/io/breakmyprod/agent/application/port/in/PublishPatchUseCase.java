package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.incident.IncidentId;
import java.net.URI;

public interface PublishPatchUseCase {

    /** Opens the pull request, or returns the existing one. */
    URI publish(IncidentId id);
}
