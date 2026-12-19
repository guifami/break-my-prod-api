package io.breakmyprod.agent.infrastructure.adapter.out.lab;

import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.domain.incident.MitigationAction;
import io.breakmyprod.agent.domain.incident.Scenario;
import org.springframework.web.client.RestClient;

/** Breaks and repairs the shop over its internal API, which the language models cannot reach. */
public class HttpChaosControl implements ChaosControl {

    private final RestClient lab;

    public HttpChaosControl(RestClient.Builder builder, String baseUrl, String token) {
        this.lab = builder.baseUrl(baseUrl).defaultHeader("X-Lab-Token", token).build();
    }

    @Override
    public void inject(Scenario scenario) {
        post("/internal/faults/{name}", scenario.name());
    }

    @Override
    public void mitigate(MitigationAction action) {
        post("/internal/mitigations/{name}", action.name());
    }

    @Override
    public void reset() {
        post("/internal/reset");
    }

    private void post(String path, Object... variables) {
        lab.post().uri(path, variables).retrieve().toBodilessEntity();
    }
}
