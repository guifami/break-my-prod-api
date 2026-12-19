package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.port.in.PublishPatchUseCase;
import io.breakmyprod.agent.application.port.out.PullRequestDraft;
import io.breakmyprod.agent.application.port.out.PullRequestGateway;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.net.URI;
import java.time.Clock;

public class PublishPatchService implements PublishPatchUseCase {

    private final IncidentLifecycle lifecycle;
    private final IncidentJournal journal;
    private final PullRequestGateway pullRequests;
    private final Clock clock;

    public PublishPatchService(IncidentLifecycle lifecycle, IncidentJournal journal, PullRequestGateway pullRequests,
                               Clock clock) {
        this.lifecycle = lifecycle;
        this.journal = journal;
        this.pullRequests = pullRequests;
        this.clock = clock;
    }

    @Override
    public URI publish(IncidentId id) {
        Incident incident = lifecycle.require(id);
        return incident.findPullRequest().orElseGet(() -> open(incident));
    }

    private URI open(Incident incident) {
        PatchProposal patch = incident.findPatch()
                .orElseThrow(() -> new PatchUnavailableException(incident.id()));
        URI url = pullRequests.open(draft(incident.id(), incident.diagnosis(), patch));
        lifecycle.apply(incident.id(), current -> current.published(url, clock.instant()));
        journal.record(incident.id(), Actor.FIXER, EventType.PATCH, "Pull request aberto: " + url);
        return url;
    }

    private static PullRequestDraft draft(IncidentId id, Diagnosis diagnosis, PatchProposal patch) {
        String body = """
                ## Incidente
                `%s`

                ## Causa raiz
                **%s** em `%s`

                %s

                ## Correção
                %s

                _Escrito por um agente de IA. Revise antes de fazer o merge._
                """.formatted(id, diagnosis.rootCause().title(), diagnosis.component(), diagnosis.summary(),
                patch.explanation());
        return new PullRequestDraft("fix/incident-" + id, "fix: " + diagnosis.rootCause().title() + " em "
                + diagnosis.component(), body, patch.original().path(), patch.patchedContent());
    }
}
