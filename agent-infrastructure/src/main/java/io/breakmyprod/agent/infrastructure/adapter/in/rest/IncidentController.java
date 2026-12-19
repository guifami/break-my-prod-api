package io.breakmyprod.agent.infrastructure.adapter.in.rest;

import io.breakmyprod.agent.application.port.in.DecideRemediationUseCase;
import io.breakmyprod.agent.application.port.in.OpenIncidentUseCase;
import io.breakmyprod.agent.application.port.in.PublishPatchUseCase;
import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.infrastructure.adapter.view.IncidentView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final OpenIncidentUseCase opening;
    private final DecideRemediationUseCase remediation;
    private final PublishPatchUseCase publishing;
    private final QueryIncidentsUseCase incidents;
    private final OwnerGate owner;

    public record OpenIncidentRequest(@NotNull Scenario scenario) {
    }

    public record PullRequestView(URI url) {
    }

    public IncidentController(OpenIncidentUseCase opening, DecideRemediationUseCase remediation,
                              PublishPatchUseCase publishing, QueryIncidentsUseCase incidents, OwnerGate owner) {
        this.opening = opening;
        this.remediation = remediation;
        this.publishing = publishing;
        this.incidents = incidents;
        this.owner = owner;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public IncidentView open(@Valid @RequestBody OpenIncidentRequest request) {
        return IncidentView.of(opening.open(request.scenario()));
    }

    @GetMapping
    public List<IncidentView> latest(@RequestParam(defaultValue = "10") int limit) {
        return incidents.latest(limit).stream().map(IncidentView::of).toList();
    }

    /** Answers 204 when nothing is broken. */
    @GetMapping("/active")
    public ResponseEntity<IncidentView> active() {
        return incidents.active().map(IncidentView::of).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}")
    public IncidentView byId(@PathVariable UUID id) {
        return IncidentView.of(incidents.byId(new IncidentId(id)));
    }

    @PostMapping("/{id}/approval")
    public IncidentView approve(@PathVariable UUID id) {
        return IncidentView.of(remediation.approve(new IncidentId(id)));
    }

    @PostMapping("/{id}/rejection")
    public IncidentView reject(@PathVariable UUID id) {
        return IncidentView.of(remediation.reject(new IncidentId(id)));
    }

    /** Only the owner of the repository can publish code written by the agents. */
    @PostMapping("/{id}/pull-request")
    public PullRequestView publish(@PathVariable UUID id,
                                   @RequestHeader(name = OwnerGate.HEADER, defaultValue = "") String token) {
        owner.check(token);
        return new PullRequestView(publishing.publish(new IncidentId(id)));
    }
}
