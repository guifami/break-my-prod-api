package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.knowledge.KnowledgeService;
import io.breakmyprod.agent.application.port.in.DecideRemediationUseCase;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.application.shop.ShopStatusService;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.MitigationAction;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.time.Clock;

public class RemediationService implements DecideRemediationUseCase {

    private final IncidentLifecycle lifecycle;
    private final IncidentJournal journal;
    private final ChaosControl chaos;
    private final Telemetry telemetry;
    private final KnowledgeService knowledge;
    private final ShopStatusService shop;
    private final Clock clock;

    public RemediationService(IncidentLifecycle lifecycle, IncidentJournal journal, ChaosControl chaos,
                              Telemetry telemetry, KnowledgeService knowledge, ShopStatusService shop,
                              Clock clock) {
        this.lifecycle = lifecycle;
        this.journal = journal;
        this.chaos = chaos;
        this.telemetry = telemetry;
        this.knowledge = knowledge;
        this.shop = shop;
        this.clock = clock;
    }

    @Override
    public Incident approve(IncidentId id) {
        Incident remediating = lifecycle.apply(id, incident -> incident.remediating(clock.instant()));
        MitigationAction action = remediating.diagnosis().rootCause().mitigation();
        journal.record(id, Actor.VISITOR, EventType.STATUS, "Aprovou a correção: " + action.description());
        boolean recovered = mitigate(id, action);
        restoreShop();
        return recovered ? resolve(id) : fail(id);
    }

    @Override
    public Incident reject(IncidentId id) {
        Incident rejected = lifecycle.apply(id,
                incident -> incident.rejected("A loja foi restaurada sem a correção.", clock.instant()));
        restoreShop();
        journal.record(id, Actor.VISITOR, EventType.STATUS, "Recusou a correção.");
        return rejected;
    }

    /** Reads the shop again at once, so nobody sees the old metrics beside the result. */
    private void restoreShop() {
        chaos.reset();
        shop.refresh();
    }

    private boolean mitigate(IncidentId id, MitigationAction action) {
        try {
            chaos.mitigate(action);
            return telemetry.health().healthy();
        } catch (RuntimeException failure) {
            journal.record(id, Actor.OPERATOR, EventType.ERROR, "A correção falhou: " + failure.getMessage());
            return false;
        }
    }

    private Incident resolve(IncidentId id) {
        Incident resolved = lifecycle.apply(id, incident -> incident.resolved(
                "As métricas voltaram ao normal depois da correção.", clock.instant()));
        knowledge.learnFrom(resolved);
        journal.record(id, Actor.OPERATOR, EventType.STATUS, resolved.outcome());
        return resolved;
    }

    private Incident fail(IncidentId id) {
        Incident failed = lifecycle.apply(id, incident -> incident.failed(
                "A correção foi aplicada, mas o sistema continuou doente.", clock.instant()));
        journal.record(id, Actor.OPERATOR, EventType.STATUS, failed.outcome());
        return failed;
    }
}
