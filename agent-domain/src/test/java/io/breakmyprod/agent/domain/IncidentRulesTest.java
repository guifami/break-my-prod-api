package io.breakmyprod.agent.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.MitigationAction;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class IncidentRulesTest {

    @ParameterizedTest
    @CsvSource({
        "INVESTIGATING, AWAITING_APPROVAL FAILED EXPIRED",
        "AWAITING_APPROVAL, REMEDIATING REJECTED EXPIRED",
        "REMEDIATING, RESOLVED FAILED EXPIRED",
        "RESOLVED, ''",
        "REJECTED, ''",
        "FAILED, ''",
        "EXPIRED, ''"
    })
    void allowsOnlyTheListedTransitions(IncidentStatus from, String expected) {
        Set<String> allowed = Arrays.stream(IncidentStatus.values())
                .filter(from::canMoveTo)
                .map(Enum::name)
                .collect(Collectors.toSet());

        assertThat(String.join(" ", allowed).split(" ")).containsExactlyInAnyOrder(expected.split(" "));
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void everyScenarioHasAnIdentifiedCauseWithASafeMitigation(Scenario scenario) {
        RootCause cause = scenario.expectedCause();

        assertThat(cause.identified()).isTrue();
        assertThat(cause.title()).isNotBlank();
        assertThat(cause.mitigation()).isNotEqualTo(MitigationAction.NONE);
        assertThat(cause.mitigation().description()).isNotBlank();
    }

    @Test
    void anUnknownCauseHasNoMitigation() {
        assertThat(RootCause.UNKNOWN.identified()).isFalse();
        assertThat(RootCause.UNKNOWN.mitigation()).isEqualTo(MitigationAction.NONE);
    }

    @Test
    void tokenUsageAddsUpAndCannotBeNegative() {
        assertThat(new TokenUsage(1, 2).plus(new TokenUsage(3, 4)).total()).isEqualTo(10);
        assertThatThrownBy(() -> new TokenUsage(-1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TokenUsage(0, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scoreboardAccuracyIsZeroBeforeTheFirstInvestigation() {
        assertThat(new Scoreboard(0, 0, 0, 0, 0).accuracy()).isZero();
        assertThat(new Scoreboard(4, 3, 2, 1.5, 10).accuracy()).isEqualTo(0.75);
    }

    @Test
    void incidentIdPrintsItsValue() {
        UUID value = UUID.randomUUID();

        assertThat(new IncidentId(value)).hasToString(value.toString());
    }
}
