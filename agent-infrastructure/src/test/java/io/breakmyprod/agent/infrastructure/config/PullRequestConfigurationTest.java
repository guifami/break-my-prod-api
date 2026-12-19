package io.breakmyprod.agent.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.breakmyprod.agent.application.incident.PullRequestsDisabledException;
import io.breakmyprod.agent.application.port.out.PullRequestDraft;
import io.breakmyprod.agent.application.port.out.PullRequestGateway;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class PullRequestConfigurationTest {

    @Test
    void withoutATokenPullRequestsAreDisabled() {
        AgentProperties properties = new AgentProperties("", List.of(), null, null, null, null, null,
                new AgentProperties.GitHub("https://api.github.com", "", "", "main"));
        PullRequestGateway gateway = new AdapterConfiguration().pullRequestGateway(RestClient.builder(), properties);
        PullRequestDraft draft = new PullRequestDraft("b", "t", "b", "p", "c");

        assertThatThrownBy(() -> gateway.open(draft)).isInstanceOf(PullRequestsDisabledException.class);
    }
}
