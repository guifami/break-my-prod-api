package io.breakmyprod.agent.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.diagnosis.Review;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.evidence.EvidenceSource;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import io.breakmyprod.agent.domain.incident.RootCause;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class EvidenceTest {

    private final EvidenceDossier dossier = new EvidenceDossier(List.of(
            new Evidence("metrics", EvidenceSource.METRICS, "a=1"),
            new Evidence("logs", EvidenceSource.LOGS, "boom")));

    @Test
    void newerEvidenceReplacesTheOneWithTheSameReference() {
        EvidenceDossier updated = dossier.with(List.of(
                new Evidence("logs", EvidenceSource.LOGS, "newer"),
                new Evidence("tool:read_source", EvidenceSource.TOOL, "class A")));

        assertThat(updated.items()).extracting(Evidence::content).containsExactly("a=1", "newer", "class A");
    }

    @Test
    void showsEachItemUnderItsReference() {
        assertThat(dossier.text()).contains("[metrics]", "a=1", "[logs]", "boom");
    }

    @Test
    void supportsOnlyDiagnosesThatCiteExistingEvidence() {
        assertThat(dossier.supports(citing(List.of("logs", "metrics")))).isTrue();
        assertThat(dossier.supports(citing(List.of("logs", "invented")))).isFalse();
        assertThat(dossier.supports(citing(List.of()))).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void evidenceNeedsAReference(String reference) {
        assertThatThrownBy(() -> new Evidence(reference, EvidenceSource.KNOWLEDGE, "x"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void healthIsDescribedInAStableOrder() {
        SystemHealth health = new SystemHealth(false, Map.of("b", 2.0, "a", 1.0));

        assertThat(health.healthy()).isFalse();
        assertThat(health.describe().lines()).containsExactly("a=1.0", "b=2.0");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.1, Double.NaN})
    void confidenceMustBeAProbability(double confidence) {
        List<String> citations = List.of();
        assertThatThrownBy(() -> new Diagnosis(RootCause.DEADLOCK, "A", "s", confidence, citations))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unknownDiagnosisHasNoConfidence() {
        Diagnosis unknown = Diagnosis.unknown("nothing found");

        assertThat(unknown.rootCause()).isEqualTo(RootCause.UNKNOWN);
        assertThat(unknown.confidence()).isZero();
    }

    @Test
    void reviewsEitherApproveOrRefute() {
        assertThat(Review.approve("fine").approved()).isTrue();
        assertThat(Review.refute("no").approved()).isFalse();
    }

    private static Diagnosis citing(List<String> citations) {
        return new Diagnosis(RootCause.DEADLOCK, "A", "s", 1, citations);
    }
}
