package io.breakmyprod.agent.application.support;

import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryIncidents implements IncidentRepository {

    private final Map<IncidentId, Incident> stored = new LinkedHashMap<>();
    private int lastLimit;

    @Override
    public void add(Incident incident) {
        stored.put(incident.id(), incident);
    }

    @Override
    public boolean replace(IncidentStatus expected, Incident next) {
        boolean current = stored.get(next.id()).status() == expected;
        if (current) {
            stored.put(next.id(), next);
        }
        return current;
    }

    @Override
    public Optional<Incident> findById(IncidentId id) {
        return Optional.ofNullable(stored.get(id));
    }

    @Override
    public List<Incident> findActive() {
        return stored.values().stream().filter(Incident::active).toList();
    }

    @Override
    public List<Incident> findLatest(int limit) {
        lastLimit = limit;
        return stored.values().stream().limit(limit).toList();
    }

    @Override
    public List<Incident> findResolved(int limit) {
        return stored.values().stream().filter(item -> item.status() == IncidentStatus.RESOLVED).limit(limit).toList();
    }

    @Override
    public Scoreboard scoreboard() {
        return new Scoreboard(stored.size(), 0, 0, 0, 0);
    }

    public int lastLimit() {
        return lastLimit;
    }
}
