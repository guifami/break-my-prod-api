package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import java.util.function.UnaryOperator;

/** Applies a transition to the stored incident, so two threads can never both win. */
public class IncidentLifecycle {

    private final IncidentRepository incidents;

    public IncidentLifecycle(IncidentRepository incidents) {
        this.incidents = incidents;
    }

    public Incident require(IncidentId id) {
        return incidents.findById(id).orElseThrow(() -> new IncidentNotFoundException(id));
    }

    public Incident apply(IncidentId id, UnaryOperator<Incident> transition) {
        Incident current = require(id);
        Incident next = transition.apply(current);
        if (!incidents.replace(current.status(), next)) {
            throw new ConcurrentUpdateException(id);
        }
        return next;
    }
}
