package io.breakmyprod.agent.infrastructure.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import io.breakmyprod.agent.application.port.out.InvestigationBrief;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.evidence.EvidenceSource;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.patch.SourceFile;
import io.breakmyprod.agent.infrastructure.adapter.out.rules.RuleBasedAgents;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RuleBasedAgentsTest {

    private final RuleBasedAgents agents = new RuleBasedAgents();

    @ParameterizedTest
    @CsvSource({
        "metrics, jvm.threads.deadlocked=2.0,   DEADLOCK,        StockTransfer",
        "logs,    Connection is not available,  CONNECTION_LEAK, OrderStore",
        "metrics, payments.queue.size=8.0,      MISSING_TIMEOUT, PaymentDispatcher",
        "metrics, cart.cache.entries=3000.0,    MEMORY_LEAK,     CartCache"
    })
    void recognizesEachSymptom(String reference, String content, RootCause cause, String component) {
        EvidenceDossier dossier = dossier(reference, content);

        Diagnosis diagnosis = agents.investigate(new InvestigationBrief(dossier, cause, List.of())).value();

        assertThat(agents.triage(dossier).value()).isEqualTo(cause);
        assertThat(diagnosis.rootCause()).isEqualTo(cause);
        assertThat(diagnosis.component()).isEqualTo(component);
        assertThat(dossier.supports(diagnosis)).isTrue();
        assertThat(agents.review(diagnosis, dossier).value().approved()).isTrue();
    }

    @Test
    void healthyNumbersAreNotSymptoms() {
        EvidenceDossier healthy = dossier("metrics",
                "jvm.threads.deadlocked=0.0\npayments.queue.size=0.0\ncart.cache.entries=12.0");

        assertThat(agents.triage(healthy).value()).isEqualTo(RootCause.UNKNOWN);
        assertThat(agents.investigate(new InvestigationBrief(healthy, RootCause.UNKNOWN, List.of())).value()
                .rootCause()).isEqualTo(RootCause.UNKNOWN);
    }

    @Test
    void refutesADiagnosisThatDoesNotMatchTheSymptom() {
        Diagnosis wrong = new Diagnosis(RootCause.MEMORY_LEAK, "CartCache", "x", 1, List.of("metrics"));

        assertThat(agents.review(wrong, dossier("metrics", "jvm.threads.deadlocked=2.0")).value().approved()).isFalse();
    }

    @Test
    void rulesNeverWriteCode() {
        assertThat(agents.write(Diagnosis.unknown("x"), new SourceFile("A", "a", "b")).value()).isEmpty();
    }

    private static EvidenceDossier dossier(String reference, String content) {
        return new EvidenceDossier(List.of(new Evidence(reference, EvidenceSource.METRICS, content)));
    }
}
