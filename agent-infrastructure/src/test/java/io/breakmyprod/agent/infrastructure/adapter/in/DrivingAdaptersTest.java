package io.breakmyprod.agent.infrastructure.adapter.in;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.breakmyprod.agent.application.incident.ConcurrentUpdateException;
import io.breakmyprod.agent.application.incident.IncidentNotFoundException;
import io.breakmyprod.agent.application.incident.PatchUnavailableException;
import io.breakmyprod.agent.application.incident.PullRequestsDisabledException;
import io.breakmyprod.agent.application.port.in.DecideRemediationUseCase;
import io.breakmyprod.agent.application.port.in.ExpireStaleIncidentsUseCase;
import io.breakmyprod.agent.application.port.in.ObserveShopUseCase;
import io.breakmyprod.agent.application.port.in.OpenIncidentUseCase;
import io.breakmyprod.agent.application.port.in.PublishPatchUseCase;
import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.domain.incident.IllegalTransitionException;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.infrastructure.adapter.in.lifecycle.StaleIncidentScheduler;
import io.breakmyprod.agent.infrastructure.adapter.in.rest.ApiExceptionHandler;
import io.breakmyprod.agent.infrastructure.adapter.in.rest.IncidentController;
import io.breakmyprod.agent.infrastructure.adapter.in.rest.OwnerGate;
import io.breakmyprod.agent.infrastructure.adapter.in.rest.OwnerOnlyException;
import io.breakmyprod.agent.infrastructure.adapter.in.rest.ShopController;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class DrivingAdaptersTest {

    private static final IncidentId ID = IncidentId.random();
    private static final String TOKEN = "secret";

    private final DecideRemediationUseCase remediation = mock(DecideRemediationUseCase.class);
    private final PublishPatchUseCase publishing = mock(PublishPatchUseCase.class);
    private final QueryIncidentsUseCase incidents = mock(QueryIncidentsUseCase.class);
    private final MockMvc http = MockMvcBuilders
            .standaloneSetup(new IncidentController(mock(OpenIncidentUseCase.class), remediation, publishing,
                    incidents, new OwnerGate(TOKEN)))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    static Stream<Arguments> publishingFailures() {
        return Stream.of(
                Arguments.of(new PatchUnavailableException(ID), 409),
                Arguments.of(new ConcurrentUpdateException(ID), 409),
                Arguments.of(new PullRequestsDisabledException(), 503));
    }

    @ParameterizedTest
    @MethodSource("publishingFailures")
    void translatesBusinessErrors(RuntimeException failure, int expected) throws Exception {
        when(publishing.publish(any())).thenThrow(failure);

        http.perform(post("/api/incidents/" + ID + "/pull-request").header("X-Owner-Token", TOKEN))
                .andExpect(status().is(expected))
                .andExpect(jsonPath("$.detail").value(failure.getMessage()));
    }

    @Test
    void anUnknownIncidentIsNotFound() throws Exception {
        when(incidents.byId(ID)).thenThrow(new IncidentNotFoundException(ID));

        http.perform(get("/api/incidents/" + ID)).andExpect(status().isNotFound());
    }

    @Test
    void aLateApprovalIsAConflict() throws Exception {
        when(remediation.approve(ID)).thenThrow(
                new IllegalTransitionException(IncidentStatus.EXPIRED, IncidentStatus.REMEDIATING));

        http.perform(post("/api/incidents/" + ID + "/approval")).andExpect(status().isConflict());
    }

    @Test
    void aVisitorCanReject() throws Exception {
        when(remediation.reject(ID)).thenReturn(Incident.open(ID, Scenario.DEADLOCK, Instant.EPOCH));

        http.perform(post("/api/incidents/" + ID + "/rejection")).andExpect(status().isOk());
    }

    @Test
    void withoutAConfiguredTokenNobodyIsTheOwner() {
        OwnerGate closed = new OwnerGate("");

        assertThatThrownBy(() -> closed.check("")).isInstanceOf(OwnerOnlyException.class);
    }

    @Test
    void thereIsNothingToShowWhileTheShopIsUnreachable() throws Exception {
        ObserveShopUseCase shop = mock(ObserveShopUseCase.class);
        when(shop.latest()).thenReturn(Optional.empty());

        MockMvcBuilders.standaloneSetup(new ShopController(shop)).build()
                .perform(get("/api/shop")).andExpect(status().isNoContent());
    }

    @Test
    void theSchedulerExpiresWhatWasAbandoned() {
        ExpireStaleIncidentsUseCase expiry = mock(ExpireStaleIncidentsUseCase.class);
        when(expiry.expireStale()).thenReturn(List.of(Incident.open(ID, Scenario.DEADLOCK, Instant.EPOCH)));

        new StaleIncidentScheduler(expiry).expireStale();

        verify(expiry).expireStale();
    }
}
