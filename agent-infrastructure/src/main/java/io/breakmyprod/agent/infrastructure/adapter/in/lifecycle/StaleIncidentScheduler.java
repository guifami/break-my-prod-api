package io.breakmyprod.agent.infrastructure.adapter.in.lifecycle;

import io.breakmyprod.agent.application.port.in.ExpireStaleIncidentsUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StaleIncidentScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(StaleIncidentScheduler.class);

    private final ExpireStaleIncidentsUseCase incidents;

    public StaleIncidentScheduler(ExpireStaleIncidentsUseCase incidents) {
        this.incidents = incidents;
    }

    @Scheduled(fixedDelayString = "${agent.incident.expiry-check-interval}")
    public void expireStale() {
        incidents.expireStale().forEach(incident -> LOG.info("Incident {} expired", incident.id()));
    }
}
