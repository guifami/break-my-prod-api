package io.breakmyprod.agent.infrastructure.config;

import io.breakmyprod.agent.application.incident.ExpireStaleIncidentsService;
import io.breakmyprod.agent.application.incident.IncidentJournal;
import io.breakmyprod.agent.application.incident.IncidentLifecycle;
import io.breakmyprod.agent.application.incident.IncidentQueryService;
import io.breakmyprod.agent.application.incident.OpenIncidentService;
import io.breakmyprod.agent.application.incident.PublishPatchService;
import io.breakmyprod.agent.application.incident.RemediationService;
import io.breakmyprod.agent.application.investigation.DiagnosisPanel;
import io.breakmyprod.agent.application.investigation.EvidenceSanitizer;
import io.breakmyprod.agent.application.investigation.InvestigationService;
import io.breakmyprod.agent.application.knowledge.HybridRetriever;
import io.breakmyprod.agent.application.knowledge.KnowledgeService;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.application.port.out.InvestigationDispatcher;
import io.breakmyprod.agent.application.port.out.KnowledgeIndex;
import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.application.port.out.PullRequestGateway;
import io.breakmyprod.agent.application.port.out.RunbookSource;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.application.port.out.TimelineBroadcaster;
import io.breakmyprod.agent.application.port.out.TimelineStore;
import io.breakmyprod.agent.application.shop.ShopStatusService;
import io.breakmyprod.agent.domain.incident.IncidentId;
import java.time.Clock;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Composition root: the only place that knows both the use cases and the framework. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(AgentProperties.class)
class UseCaseConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    IncidentLifecycle incidentLifecycle(IncidentRepository incidents) {
        return new IncidentLifecycle(incidents);
    }

    @Bean
    IncidentJournal incidentJournal(TimelineStore store, TimelineBroadcaster broadcaster, Clock clock) {
        return new IncidentJournal(store, broadcaster, clock);
    }

    @Bean
    EvidenceSanitizer evidenceSanitizer(AgentProperties properties) {
        return new EvidenceSanitizer(properties.incident().maxEvidenceLength());
    }

    @Bean
    KnowledgeService knowledgeService(List<KnowledgeSearcher> searchers, List<KnowledgeIndex> indexes,
                                      RunbookSource runbooks, IncidentRepository incidents) {
        return new KnowledgeService(new HybridRetriever(searchers), indexes, runbooks, incidents);
    }

    @Bean
    InvestigationService investigationService(IncidentLifecycle lifecycle, IncidentJournal journal,
                                              ChaosControl chaos, Telemetry telemetry, EvidenceSanitizer sanitizer,
                                              KnowledgeService knowledge, AgentTeam team,
                                              AgentProperties properties, Clock clock) {
        DiagnosisPanel panel = new DiagnosisPanel(team.investigator(), team.reviewer(),
                properties.incident().maxReviewRounds());
        return new InvestigationService(lifecycle, journal, chaos, telemetry, sanitizer, knowledge, team.triage(),
                panel, team.patchAuthor(), clock);
    }

    @Bean
    OpenIncidentService openIncidentService(IncidentRepository incidents, IncidentJournal journal,
                                            InvestigationDispatcher dispatcher, Clock clock) {
        return new OpenIncidentService(incidents, journal, dispatcher, IncidentId::random, clock);
    }

    @Bean
    RemediationService remediationService(IncidentLifecycle lifecycle, IncidentJournal journal, ChaosControl chaos,
                                          Telemetry telemetry, KnowledgeService knowledge, ShopStatusService shop,
                                          Clock clock) {
        return new RemediationService(lifecycle, journal, chaos, telemetry, knowledge, shop, clock);
    }

    @Bean
    PublishPatchService publishPatchService(IncidentLifecycle lifecycle, IncidentJournal journal,
                                            PullRequestGateway pullRequests, Clock clock) {
        return new PublishPatchService(lifecycle, journal, pullRequests, clock);
    }

    @Bean
    ExpireStaleIncidentsService expireStaleIncidentsService(IncidentRepository incidents,
                                                            IncidentLifecycle lifecycle, IncidentJournal journal,
                                                            ChaosControl chaos, AgentProperties properties,
                                                            Clock clock) {
        return new ExpireStaleIncidentsService(incidents, lifecycle, journal, chaos,
                properties.incident().maxIdle(), clock);
    }

    @Bean
    ShopStatusService shopStatusService(Telemetry telemetry) {
        return new ShopStatusService(telemetry);
    }

    @Bean
    IncidentQueryService incidentQueryService(IncidentRepository incidents, TimelineStore timeline,
                                              IncidentLifecycle lifecycle) {
        return new IncidentQueryService(incidents, timeline, lifecycle);
    }
}
